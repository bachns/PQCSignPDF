package org.vgca.qsignpdf.service;

import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.cms.Attribute;
import org.bouncycastle.asn1.cms.AttributeTable;
import org.bouncycastle.asn1.cms.ContentInfo;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cms.*;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jcajce.interfaces.MLDSAPublicKey;
import org.bouncycastle.jcajce.interfaces.SLHDSAPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jce.spec.ECNamedCurveSpec;
import org.bouncycastle.tsp.TimeStampToken;
import org.bouncycastle.util.Store;
import org.vgca.qsignpdf.config.ConfigService;
import org.vgca.qsignpdf.model.CertificateInfo;
import org.vgca.qsignpdf.model.TsaInfo;
import org.vgca.qsignpdf.model.VerificationResult;
import org.vgca.qsignpdf.model.VerificationResult.VerificationStatus;
import org.vgca.qsignpdf.util.CertificateUtils;
import org.vgca.qsignpdf.util.OidLookup;

import java.security.PublicKey;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Collection;
import java.util.Date;

// Catalyst hybrid cert support

@Slf4j
public class SignatureVerifier {

    private final CertificateValidator certificateValidator;

    public SignatureVerifier(CertificateValidator certificateValidator) {
        this.certificateValidator = certificateValidator;
    }

    public VerificationResult verifySignature(byte[] signedContent, byte[] cmsBytes, boolean coversWholeDoc) {
        try {
            CMSSignedData signedData = new CMSSignedData(
                    new CMSProcessableByteArray(signedContent),
                    cmsBytes);

            SignerInformation signerInfo = getSignerInformation(signedData);
            if (signerInfo == null) {
                return createErrorResult("No signer information found");
            }

            String digestOid = signerInfo.getDigestAlgorithmID().getAlgorithm().getId();
            String encryptionOid = signerInfo.getEncryptionAlgOID();
            String digestAlgorithm = OidLookup.getInstance().getName(digestOid).name();
            String signatureAlgorithm = OidLookup.getInstance().getName(encryptionOid).name();

            X509CertificateHolder certHolder = getCertificateHolder(signedData, signerInfo);
            if (certHolder == null) {
                return createErrorResult("No certificate found in signature");
            }

            boolean digestOk = verifySignatureCryptographically(signerInfo, certHolder);
            if (!digestOk) {
                return createResult(VerificationStatus.INVALID,
                        "Cryptographic verification failed — signature may be from an incompatible format",
                        digestAlgorithm, signatureAlgorithm, certHolder, null);
            }

            if (!coversWholeDoc) {
                return createResult(VerificationStatus.DOCUMENT_MODIFIED,
                        "Document has been modified after signing",
                        digestAlgorithm, signatureAlgorithm, certHolder, null);
            }

            X509Certificate cert = new JcaX509CertificateConverter().getCertificate(certHolder);
            VerificationStatus validityStatus = checkCertificateValidity(cert);
            if (validityStatus != VerificationStatus.VALID) {
                return createResult(validityStatus, validityStatus.getDescription(),
                        digestAlgorithm, signatureAlgorithm, certHolder, null);
            }

            if (certificateValidator != null) {
                boolean chainValid = certificateValidator.verifyCertificateChain(cert);
                if (!chainValid) {
                    return createResult(VerificationStatus.UNTRUSTED,
                            "Certificate chain validation failed",
                            digestAlgorithm, signatureAlgorithm, certHolder, null);
                }
            }

            TsaInfo tsaInfo = null;
            if (ConfigService.getInstance().getAppConfig().isVerifyTsa()) {
                VerificationResult tsaResult = verifyTimestamp(signerInfo);
                if (tsaResult != null) {
                    if (tsaResult.status() != VerificationStatus.VALID) {
                        return createResult(tsaResult.status(),
                                "TSA Verification Failed: " + tsaResult.message(),
                                digestAlgorithm, signatureAlgorithm, certHolder, null);
                    }
                    tsaInfo = tsaResult.tsaInfo();
                }
            }

            boolean isHybrid = false;
            VerificationStatus pqcStatus = null;
            String pqcMessage = null;
            AttributeTable unsignedAttrs = signerInfo.getUnsignedAttributes();
            if (unsignedAttrs != null) {
                Attribute mldsaAttr = unsignedAttrs.get(SignatureService.ML_DSA_44_ATTR_OID);
                if (mldsaAttr != null) {
                    isHybrid = true;
                    log.debug("Hybrid signature detected — ML-DSA-44 unsigned attribute found");
                    try {
                        byte[] rawMldsaSig = DEROctetString.getInstance(
                                mldsaAttr.getAttrValues().getObjectAt(0)).getOctets();

                        PublicKey mldsaPublicKey = findMldsaPublicKeyInStore(signedData);

                        if (mldsaPublicKey == null) {
                            pqcStatus = VerificationStatus.ERROR;
                            pqcMessage = "ML-DSA public key not found in CMS certificates";
                        } else {
                            java.security.Signature mldsaVerifier = java.security.Signature.getInstance(
                                    "ML-DSA", BouncyCastleProvider.PROVIDER_NAME);
                            mldsaVerifier.initVerify(mldsaPublicKey);
                            mldsaVerifier.update(signedContent);
                            boolean mldsaOk = mldsaVerifier.verify(rawMldsaSig);
                            pqcStatus = mldsaOk ? VerificationStatus.VALID : VerificationStatus.INVALID;
                            pqcMessage = mldsaOk
                                    ? "ML-DSA-44 signature verified successfully"
                                    : "ML-DSA-44 signature verification failed";
                            log.info("Hybrid ML-DSA verification: {}", pqcMessage);
                        }
                    } catch (Exception e) {
                        log.warn("Failed to verify ML-DSA hybrid attribute: {}", e.getMessage());
                        pqcStatus = VerificationStatus.ERROR;
                        pqcMessage = "ML-DSA verification error: " + e.getMessage();
                    }
                }
            }

            return new VerificationResult(
                    VerificationStatus.VALID, "Signature verified successfully",
                    digestAlgorithm, signatureAlgorithm,
                    extractCertificateInfo(certHolder), tsaInfo,
                    isHybrid, pqcStatus, pqcMessage);

        } catch (CMSException e) {
            log.error("Error verifying signature", e);
            return createErrorResult("Error during verification: " + e.getMessage());
        } catch (Exception e) {
            log.error("Unexpected error verifying signature", e);
            return createErrorResult("Unexpected error: " + e.getMessage());
        }
    }

    private SignerInformation getSignerInformation(CMSSignedData signedData) {
        Collection<SignerInformation> signers = signedData.getSignerInfos().getSigners();
        return signers.isEmpty() ? null : signers.iterator().next();
    }

    @SuppressWarnings("unchecked")
    private X509CertificateHolder getCertificateHolder(CMSSignedData signedData, SignerInformation signerInfo) {
        Store<X509CertificateHolder> certStore = signedData.getCertificates();
        Collection<X509CertificateHolder> certHolders = certStore.getMatches(signerInfo.getSID());
        return certHolders.isEmpty() ? null : certHolders.iterator().next();
    }

    private static final String ML_DSA_44_OID = "2.16.840.1.101.3.4.3.17";
    private static final String ML_DSA_65_OID = "2.16.840.1.101.3.4.3.18";
    private static final String ML_DSA_87_OID = "2.16.840.1.101.3.4.3.19";
    private static final ASN1ObjectIdentifier SUBJECT_ALT_PUBLIC_KEY_INFO_OID =
            new ASN1ObjectIdentifier("2.5.29.72");

    private boolean verifySignatureCryptographically(
            SignerInformation signerInfo, X509CertificateHolder certHolder) {
        try {
            String encAlgOid = signerInfo.getEncryptionAlgOID();
            boolean isPqc = ML_DSA_44_OID.equals(encAlgOid)
                    || ML_DSA_65_OID.equals(encAlgOid)
                    || ML_DSA_87_OID.equals(encAlgOid);

            PublicKey publicKey = isPqc
                    ? extractPqcPublicKey(certHolder)
                    : extractTraditionalPublicKey(certHolder);

            if (publicKey == null) {
                log.warn("Could not extract appropriate public key for algorithm OID: {}", encAlgOid);
                return false;
            }

            log.debug("Verifying {} signature with {} key ({})",
                    isPqc ? "PQC" : "traditional", publicKey.getAlgorithm(), encAlgOid);

            return signerInfo.verify(
                    new JcaSimpleSignerInfoVerifierBuilder()
                            .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                            .build(publicKey));

        } catch (CMSSignerDigestMismatchException e) {
            log.warn("Signature message-digest mismatch — possibly created by an incompatible tool: {}",
                    e.getMessage());
            return false;
        } catch (Exception e) {
            log.warn("Cryptographic verification failed: {}", e.getMessage());
            return false;
        }
    }

    private PublicKey extractPqcPublicKey(X509CertificateHolder certHolder) {
        try {
            org.bouncycastle.asn1.x509.Extension altExt =
                    certHolder.getExtensions() != null
                            ? certHolder.getExtensions().getExtension(SUBJECT_ALT_PUBLIC_KEY_INFO_OID)
                            : null;

            if (altExt != null) {
                SubjectPublicKeyInfo altSpki = SubjectPublicKeyInfo.getInstance(
                        altExt.getParsedValue());
                PublicKey altKey = org.bouncycastle.jce.provider.BouncyCastleProvider.getPublicKey(altSpki);
                log.debug("Using Catalyst SubjectAltPublicKeyInfo key: {}", altKey.getAlgorithm());
                return altKey;
            }
        } catch (Exception e) {
            log.debug("Failed to extract SubjectAltPublicKeyInfo: {}", e.getMessage());
        }

        // Fallback: dùng chính SubjectPublicKeyInfo (non-Catalyst ML-DSA cert)
        try {
            return org.bouncycastle.jce.provider.BouncyCastleProvider.getPublicKey(
                    certHolder.getSubjectPublicKeyInfo());
        } catch (Exception e) {
            log.warn("Cannot extract PQC public key: {}", e.getMessage());
            return null;
        }
    }

    private PublicKey extractTraditionalPublicKey(X509CertificateHolder certHolder) {
        try {
            return org.bouncycastle.jce.provider.BouncyCastleProvider.getPublicKey(
                    certHolder.getSubjectPublicKeyInfo());
        } catch (Exception e) {
            log.warn("Cannot extract traditional public key: {}", e.getMessage());
            return null;
        }
    }


    private VerificationStatus checkCertificateValidity(X509Certificate cert) {
        Date now = new Date();
        try {
            cert.checkValidity(now);
            return VerificationStatus.VALID;
        } catch (CertificateExpiredException e) {
            return VerificationStatus.CERTIFICATE_EXPIRED;
        } catch (CertificateNotYetValidException e) {
            return VerificationStatus.CERTIFICATE_NOT_YET_VALID;
        }
    }

    private VerificationResult createResult(VerificationStatus status, String message,
            String digestAlgorithm, String signatureAlgorithm,
            X509CertificateHolder certHolder, TsaInfo tsaInfo) {
        CertificateInfo certInfo = extractCertificateInfo(certHolder);
        return new VerificationResult(status, message, digestAlgorithm, signatureAlgorithm, certInfo, tsaInfo);
    }

    private PublicKey findMldsaPublicKeyInStore(CMSSignedData signedData) {
        try {
            Store<X509CertificateHolder> certStore = signedData.getCertificates();
            Collection<X509CertificateHolder> allCerts = certStore.getMatches(null);
            for (X509CertificateHolder holder : allCerts) {
                PublicKey pqcKey = extractPqcPublicKey(holder);
                if (pqcKey instanceof MLDSAPublicKey || pqcKey instanceof SLHDSAPublicKey
                        || (pqcKey != null && pqcKey.getAlgorithm().startsWith("ML-DSA"))) {
                    return pqcKey;
                }
            }
        } catch (Exception e) {
            log.warn("Error scanning certificates for ML-DSA key: {}", e.getMessage());
        }
        return null;
    }

    private VerificationResult createErrorResult(String message) {
        return new VerificationResult(VerificationStatus.ERROR, message, null, null, null, null);
    }

    private static CertificateInfo extractCertificateInfo(X509CertificateHolder certHolder) {
        String algorithm = "Unknown";
        String parameter = "";
        try {
            PublicKey publicKey = new JcaX509CertificateConverter()
                    .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                    .getCertificate(certHolder)
                    .getPublicKey();

            algorithm = publicKey.getAlgorithm();
            switch (publicKey) {
                case RSAPublicKey rsaPublicKey ->
                    parameter = String.format("%d bit", rsaPublicKey.getModulus().bitLength());
                case ECPublicKey ecPublicKey -> {
                    if (ecPublicKey.getParams() instanceof ECNamedCurveSpec namedCurveSpec) {
                        parameter = namedCurveSpec.getName();
                    } else {
                        parameter = "EC " + ecPublicKey.getParams().getCurve().getField().getFieldSize() + " bit";
                    }
                }
                case MLDSAPublicKey mlDsaPublicKey -> parameter = mlDsaPublicKey.getAlgorithm();
                case SLHDSAPublicKey slhDsaPublicKey -> parameter = slhDsaPublicKey.getAlgorithm();
                default -> log.warn("Unsupported public key type: {}", publicKey.getClass().getName());
            }
        } catch (Exception e) {
            log.warn("Failed to extract public key info from certificate: {}", e.getMessage());
        }

        String altKeyAlgorithm = null;
        String altKeyParameter = null;
        try {
            org.bouncycastle.asn1.x509.Extension altExt =
                    certHolder.getExtensions() != null
                            ? certHolder.getExtensions().getExtension(SUBJECT_ALT_PUBLIC_KEY_INFO_OID)
                            : null;
            if (altExt != null) {
                SubjectPublicKeyInfo altSpki = SubjectPublicKeyInfo.getInstance(altExt.getParsedValue());
                PublicKey altKey = org.bouncycastle.jce.provider.BouncyCastleProvider.getPublicKey(altSpki);
                if (altKey != null) {
                    altKeyAlgorithm = altKey.getAlgorithm();
                    // Mô tả chi tiết variant PQC
                    altKeyParameter = describeAltKey(altKey, altSpki);
                    log.debug("Catalyst alt key found: {} ({})", altKeyAlgorithm, altKeyParameter);
                }
            }
        } catch (Exception e) {
            log.debug("No SubjectAltPublicKeyInfo in cert (not a Catalyst cert): {}", e.getMessage());
        }

        return CertificateInfo.builder()
                .subject(certHolder.getSubject().toString())
                .issuer(certHolder.getIssuer().toString())
                .serialNumber(certHolder.getSerialNumber().toString(16).toUpperCase())
                .notBefore(certHolder.getNotBefore().toInstant())
                .notAfter(certHolder.getNotAfter().toInstant())
                .commonName(CertificateUtils.extractCommonName(certHolder.getSubject().toString()))
                .algorithm(algorithm)
                .parameter(parameter)
                .altKeyAlgorithm(altKeyAlgorithm)
                .altKeyParameter(altKeyParameter)
                .build();
    }

    private static String describeAltKey(PublicKey altKey,
            SubjectPublicKeyInfo altSpki) {
        try {
            String algOid = altSpki.getAlgorithm().getAlgorithm().getId();
            // ML-DSA family (NIST FIPS 204)
            if (algOid.startsWith("2.16.840.1.101.3.4.3.")) {
                return switch (algOid) {
                    case "2.16.840.1.101.3.4.3.17" -> "ML-DSA-44 (NIST FIPS 204)";
                    case "2.16.840.1.101.3.4.3.18" -> "ML-DSA-65 (NIST FIPS 204)";
                    case "2.16.840.1.101.3.4.3.19" -> "ML-DSA-87 (NIST FIPS 204)";
                    default -> altKey.getAlgorithm() + " (OID " + algOid + ")";
                };
            }
            // SLH-DSA family (NIST FIPS 205)
            // Từ .20 -> .30
            if (algOid.startsWith("2.16.840.1.101.3.4.3.2")) {
                return altKey.getAlgorithm() + " (NIST FIPS 205)";
            }
            if (algOid.startsWith("2.16.840.1.101.3.4.3.30")) {
                return altKey.getAlgorithm() + " (NIST FIPS 205)";
            }
            if (algOid.startsWith("2.16.840.1.101.3.4.4.")) {
                return altKey.getAlgorithm() + " (NIST FIPS 203)";
            }
            return altKey.getAlgorithm() + " (OID " + algOid + ")";
        } catch (Exception e) {
            return altKey.getAlgorithm();
        }
    }

    private VerificationResult verifyTimestamp(SignerInformation signerInfo) {
        AttributeTable unsignedAttributes = signerInfo.getUnsignedAttributes();
        if (unsignedAttributes == null) {
            return null;
        }

        Attribute attribute = unsignedAttributes.get(
                new ASN1ObjectIdentifier("1.2.840.113549.1.9.16.2.14"));
        if (attribute == null) {
            return null;
        }

        try {
            ASN1Encodable asn1Encodable = attribute.getAttrValues().getObjectAt(0);
            ContentInfo contentInfo = ContentInfo.getInstance(asn1Encodable);
            TimeStampToken timeStampToken = new TimeStampToken(contentInfo);

            var tsaInfo = timeStampToken.getTimeStampInfo();
            log.info("Timestamp token loaded, algorithm: {}",
                    tsaInfo.getHashAlgorithm().getAlgorithm().getId());

            CertificateInfo tsaCertInfo = null;
            try {
                Store<X509CertificateHolder> tsaCerts = timeStampToken.getCertificates();
                Collection<X509CertificateHolder> holders = tsaCerts.getMatches(null);
                if (!holders.isEmpty()) {
                    tsaCertInfo = extractCertificateInfo(holders.iterator().next());
                }
            } catch (Exception e) {
                log.warn("Could not extract TSA certificate info", e);
            }

            String imprintAlgOid = tsaInfo.getHashAlgorithm().getAlgorithm().getId();
            String imprintAlgName = OidLookup.getInstance().getName(imprintAlgOid).name();
            String policy = tsaInfo.getPolicy() != null ? tsaInfo.getPolicy().getId() : null;

            TsaInfo extractedTsaInfo = TsaInfo.builder()
                    .serialNumber(tsaInfo.getSerialNumber().toString(16).toUpperCase())
                    .genTime(tsaInfo.getGenTime().toInstant())
                    .messageImprintAlgorithm(imprintAlgName)
                    .policy(policy)
                    .tsaCertInfo(tsaCertInfo)
                    .build();

            return new VerificationResult(VerificationStatus.VALID, "Timestamp verified",
                    null, null, null, extractedTsaInfo);

        } catch (Exception e) {
            log.error("Failed to verify timestamp token", e);
            return new VerificationResult(VerificationStatus.ERROR,
                    "Invalid Timestamp Token", null, null, null, null);
        }
    }
}