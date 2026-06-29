package org.vgca.qsignpdf.service;

import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.PdfDictionary;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.StampingProperties;
import com.itextpdf.signatures.IExternalSignatureContainer;
import com.itextpdf.signatures.PdfSigner;
import com.itextpdf.signatures.SignatureUtil;
import com.itextpdf.signatures.SignerProperties;
import javafx.concurrent.Task;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.DERSet;
import org.bouncycastle.asn1.cms.Attribute;
import org.bouncycastle.asn1.cms.AttributeTable;
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.*;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.tsp.TimeStampRequest;
import org.bouncycastle.tsp.TimeStampRequestGenerator;
import org.bouncycastle.tsp.TimeStampResponse;
import org.bouncycastle.tsp.TimeStampToken;
import org.bouncycastle.util.io.Streams;
import org.vgca.qsignpdf.config.AppConfig;
import org.vgca.qsignpdf.config.ConfigService;
import org.vgca.qsignpdf.model.SigningMode;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.*;


@Slf4j
public class SignatureService {

    public static final ASN1ObjectIdentifier ML_DSA_44_ATTR_OID =
            new ASN1ObjectIdentifier("2.16.840.1.101.3.4.3.17").intern();

    public SignatureService() {
        BCProviderLoader.load();
    }

    public Task<Boolean> createSignTask(File inputFile, File outputFile,
            int pageNumber, int x, int y, int width, int height) {
        return new Task<>() {
            @Override
            protected Boolean call() throws Exception {
                return sign(inputFile, outputFile, pageNumber, x, y, width, height);
            }
        };
    }

    public boolean sign(File inputFile, File outputFile,
            int pageNumber, int x, int y, int width, int height) throws Exception {
        AppConfig config = ConfigService.getInstance().getAppConfig();
        validateConfig(config);

        KeyStore ks = KeyStore.getInstance("PKCS12", BouncyCastleProvider.PROVIDER_NAME);
        ks.load(new FileInputStream(config.getKeyStorePath()),
                config.getKeyStorePassword().toCharArray());

        SigningMode mode = config.getSigningMode() != null
                ? config.getSigningMode()
                : SigningMode.PQC_ONLY;
        log.info("Signing mode: {}", mode);

        switch (mode) {
            case PQC_ONLY -> signPqcOnly(ks, config, inputFile, outputFile,
                    pageNumber, x, y, width, height);
            case TRADITIONAL_ONLY -> signTraditionalOnly(ks, config, inputFile, outputFile,
                    pageNumber, x, y, width, height);
            case HYBRID -> signHybrid(ks, config, inputFile, outputFile,
                    pageNumber, x, y, width, height);
        }
        return true;
    }


    private void signPqcOnly(KeyStore ks, AppConfig config,
            File inputFile, File outputFile,
            int pageNumber, int x, int y, int width, int height) throws Exception {
        String alias = resolveAlias(ks, config.getPqcAlias(), "ml-dsa");
        log.info("PQC signing with alias: {}", alias);

        PrivateKey privateKey = loadKey(ks, alias, config.getKeyStorePassword());
        Certificate[] chain = ks.getCertificateChain(alias);

        String tsaUrl = config.isTsaEnabled() ? config.getTsaUrl() : null;
        IExternalSignatureContainer container = new CmsSignatureContainer(
                privateKey, chain, tsaUrl, "ML-DSA", "Signature_MLDSA");

        signWithContainer(inputFile, outputFile, container,
                pageNumber, x, y, width, height, "Signature_MLDSA",
                131072 + (tsaUrl != null ? 10240 : 0));
    }

    private void signTraditionalOnly(KeyStore ks, AppConfig config,
            File inputFile, File outputFile,
            int pageNumber, int x, int y, int width, int height) throws Exception {
        String alias = resolveAlias(ks, config.getTraditionalAlias(), "ecc");
        log.info("Traditional signing with alias: {}", alias);

        PrivateKey privateKey = loadKey(ks, alias, config.getKeyStorePassword());
        Certificate[] chain = ks.getCertificateChain(alias);
        String sigAlgorithm = resolveSignatureAlgorithm(chain);

        String tsaUrl = config.isTsaEnabled() ? config.getTsaUrl() : null;
        IExternalSignatureContainer container = new CmsSignatureContainer(
                privateKey, chain, tsaUrl, sigAlgorithm, "Signature_TRAD");

        signWithContainer(inputFile, outputFile, container,
                pageNumber, x, y, width, height, "Signature_TRAD",
                32768 + (tsaUrl != null ? 10240 : 0));
    }


    private void signHybrid(KeyStore ks, AppConfig config,
            File inputFile, File outputFile,
            int pageNumber, int x, int y, int width, int height) throws Exception {

        String pqcAlias  = resolveAlias(ks, config.getPqcAlias(), "ml-dsa");
        String tradAlias = resolveAlias(ks, config.getTraditionalAlias(), "ecc");
        log.info("Hybrid signing: PQC alias={}, Traditional alias={}", pqcAlias, tradAlias);

        PrivateKey mldsaKey    = loadKey(ks, pqcAlias, config.getKeyStorePassword());
        Certificate[] mldsaChain = ks.getCertificateChain(pqcAlias);

        PrivateKey eccKey    = loadKey(ks, tradAlias, config.getKeyStorePassword());
        Certificate[] eccChain = ks.getCertificateChain(tradAlias);
        String eccAlgorithm  = resolveSignatureAlgorithm(eccChain);
        String tsaUrl = config.isTsaEnabled() ? config.getTsaUrl() : null;
        int estimatedSize = 65536 + (tsaUrl != null ? 10240 : 0);

        CmsHybridContainer container = new CmsHybridContainer(
                eccKey, eccChain, mldsaKey, mldsaChain, tsaUrl, eccAlgorithm);

        signWithContainer(inputFile, outputFile, container,
                pageNumber, x, y, width, height, "Signature_HYBRID", estimatedSize);

        log.info("Hybrid signing complete: {}", outputFile.getName());
    }


    private void signWithContainer(File inputFile, File outputFile,
            IExternalSignatureContainer container,
            int pageNumber, int x, int y, int width, int height,
            String fieldName, int estimatedSize) throws Exception {

        boolean hasExistingSignatures = false;
        try (PdfReader testReader = new PdfReader(new FileInputStream(inputFile));
             com.itextpdf.kernel.pdf.PdfDocument testDoc = new com.itextpdf.kernel.pdf.PdfDocument(testReader)) {
            SignatureUtil signUtil = new SignatureUtil(testDoc);
            hasExistingSignatures = !signUtil.getSignatureNames().isEmpty();
        } catch (Exception e) {
            log.warn("Lỗi khi kiểm tra chữ ký hiện có, giả định không có chữ ký: {}", e.getMessage());
        }

        try (PdfReader reader = new PdfReader(new FileInputStream(inputFile));
             FileOutputStream os = new FileOutputStream(outputFile)) {
             
            StampingProperties props = new StampingProperties();
            if (hasExistingSignatures) {
                props.useAppendMode();
            }
            
            SignerProperties signerProps =
                    buildSignerProperties(fieldName, pageNumber, x, y, width, height,
                            ConfigService.getInstance().getAppConfig());
            PdfSigner signer = new PdfSigner(reader, os, props);
            signer.setSignerProperties(signerProps);
            signer.signExternalContainer(container, estimatedSize);
        }
    }

    private SignerProperties buildSignerProperties(
            String fieldName, int pageNumber, int x, int y, int width, int height,
            AppConfig config) {
        SignerProperties props =
                new SignerProperties()
                        .setPageRect(new Rectangle(x, y, width, height))
                        .setPageNumber(pageNumber + 1)
                        .setReason("Ký số tài liệu PDF")
                        .setLocation("Hà Nội, Việt Nam")
                        .setContact("bachns@ca.gov.vn")
                        .setFieldName(fieldName);

        if (config.getImagePath() != null && !config.getImagePath().isEmpty()) {
            try {
                com.itextpdf.forms.form.element.SignatureFieldAppearance appearance =
                        new com.itextpdf.forms.form.element.SignatureFieldAppearance(fieldName);
                appearance.setContent(
                        com.itextpdf.io.image.ImageDataFactory.create(config.getImagePath()));
                props.setSignatureAppearance(appearance);
            } catch (Exception e) {
                log.warn("Could not load signature image: {}", e.getMessage());
            }
        }
        return props;
    }

    private String resolveAlias(KeyStore ks, String preferredAlias, String fallback) throws Exception {
        if (preferredAlias != null && !preferredAlias.isBlank() && ks.isKeyEntry(preferredAlias)) {
            return preferredAlias;
        }
        if (ks.isKeyEntry(fallback)) {
            log.warn("Alias '{}' not found, falling back to '{}'", preferredAlias, fallback);
            return fallback;
        }
        Enumeration<String> aliases = ks.aliases();
        while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            if (ks.isKeyEntry(alias)) {
                log.warn("Alias '{}' not found, using first available: '{}'", preferredAlias, alias);
                return alias;
            }
        }
        throw new IllegalStateException("No private key found in keystore for alias: " + preferredAlias);
    }

    private PrivateKey loadKey(KeyStore ks, String alias, String password) throws Exception {
        return (PrivateKey) ks.getKey(alias, password.toCharArray());
    }

    private String resolveSignatureAlgorithm(Certificate[] chain) {
        if (chain == null || chain.length == 0) return "SHA256withECDSA";
        String keyAlgorithm = chain[0].getPublicKey().getAlgorithm();
        return switch (keyAlgorithm.toUpperCase()) {
            case "EC", "ECDSA" -> "SHA256withECDSA";
            case "RSA" -> "SHA256withRSA";
            default -> {
                log.warn("Unknown key algorithm '{}', defaulting to SHA256withECDSA", keyAlgorithm);
                yield "SHA256withECDSA";
            }
        };
    }

    private void validateConfig(AppConfig config) {
        if (config.getKeyStorePath() == null
                || config.getKeyStorePath().isEmpty()
                || config.getKeyStorePassword().isEmpty()) {
            throw new IllegalStateException("Key store path or password is empty");
        }
    }

    private static class CmsSignatureContainer implements IExternalSignatureContainer {

        private final PrivateKey privateKey;
        private final Certificate[] chain;
        private final String tsaUrl;
        private final String signatureAlgorithm;
        private final String fieldName;

        CmsSignatureContainer(PrivateKey privateKey, Certificate[] chain,
                String tsaUrl, String signatureAlgorithm, String fieldName) {
            this.privateKey = privateKey;
            this.chain = chain;
            this.tsaUrl = tsaUrl;
            this.signatureAlgorithm = signatureAlgorithm;
            this.fieldName = fieldName;
        }

        @Override
        public void modifySigningDictionary(PdfDictionary signDic) {
            signDic.put(PdfName.Filter, PdfName.Adobe_PPKLite);
            signDic.put(PdfName.SubFilter, PdfName.Adbe_pkcs7_detached);
        }

        @Override
        public byte[] sign(InputStream rangeStream) throws GeneralSecurityException {
            try {
                byte[] signedContent = Streams.readAll(rangeStream);

                List<X509Certificate> certList = new ArrayList<>();
                for (Certificate cert : chain) {
                    if (cert instanceof X509Certificate x509) certList.add(x509);
                }
                JcaCertStore certStore = new JcaCertStore(certList);

                ContentSigner contentSigner = new JcaContentSignerBuilder(signatureAlgorithm)
                        .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                        .build(privateKey);

                SignerInfoGenerator sig = new JcaSignerInfoGeneratorBuilder(
                        new JcaDigestCalculatorProviderBuilder()
                                .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                                .build())
                        .build(contentSigner, (X509Certificate) chain[0]);

                CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
                gen.addSignerInfoGenerator(sig);
                gen.addCertificates(certStore);

                CMSSignedData signedData = gen.generate(
                        new CMSProcessableByteArray(signedContent), false);

                if (tsaUrl != null && !tsaUrl.isEmpty()) {
                    signedData = addTimestamp(signedData, tsaUrl);
                }

                log.debug("CmsSignatureContainer.sign [{}] contentLen={} cmsLen={}",
                        fieldName, signedContent.length, signedData.getEncoded().length);
                return signedData.getEncoded();

            } catch (GeneralSecurityException e) {
                throw e;
            } catch (Exception e) {
                throw new GeneralSecurityException(
                        signatureAlgorithm + " signing failed: " + e.getMessage(), e);
            }
        }

        private CMSSignedData addTimestamp(CMSSignedData signedData, String tsaUrl) {
            try {
                SignerInformation signerInfo = signedData.getSignerInfos().getSigners().iterator().next();
                byte[] signature = signerInfo.getSignature();

                org.bouncycastle.tsp.TimeStampRequestGenerator tsaReqGen =
                        new org.bouncycastle.tsp.TimeStampRequestGenerator();
                tsaReqGen.setCertReq(true);

                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                byte[] signatureHash = md.digest(signature);

                org.bouncycastle.tsp.TimeStampRequest tsaRequest = tsaReqGen.generate(
                        org.bouncycastle.asn1.ASN1ObjectIdentifier.getInstance(
                                org.bouncycastle.asn1.nist.NISTObjectIdentifiers.id_sha256),
                        signatureHash);

                java.net.URL tsaEndpoint = new java.net.URL(tsaUrl);
                java.net.HttpURLConnection conn =
                        (java.net.HttpURLConnection) tsaEndpoint.openConnection();
                conn.setDoOutput(true);
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/timestamp-query");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);
                try (var out = conn.getOutputStream()) { out.write(tsaRequest.getEncoded()); }

                org.bouncycastle.tsp.TimeStampResponse tsaResponse;
                try (var in = conn.getInputStream()) {
                    tsaResponse = new org.bouncycastle.tsp.TimeStampResponse(in.readAllBytes());
                }
                tsaResponse.validate(tsaRequest);
                org.bouncycastle.tsp.TimeStampToken tsToken = tsaResponse.getTimeStampToken();
                if (tsToken == null) {
                    log.warn("TSA returned no token, proceeding without TSA.");
                    return signedData;
                }

                byte[] tsTokenEncoded = tsToken.getEncoded();
                Hashtable<ASN1ObjectIdentifier, Attribute> attrs = signerInfo.getUnsignedAttributes() != null
                        ? signerInfo.getUnsignedAttributes().toHashtable()
                        : new Hashtable<>();
                attrs.put(
                        org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers.id_aa_signatureTimeStampToken,
                        new Attribute(
                                org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers.id_aa_signatureTimeStampToken,
                                new DERSet(org.bouncycastle.asn1.ASN1Primitive.fromByteArray(tsTokenEncoded))));

                return CMSSignedData.replaceSigners(signedData, new SignerInformationStore(
                        List.of(SignerInformation.replaceUnsignedAttributes(
                                signerInfo, new AttributeTable(attrs)))));

            } catch (Exception e) {
                log.warn("Failed to add timestamp, proceeding without TSA: {}", e.getMessage());
                return signedData;
            }
        }
    }

    private record CmsHybridContainer(PrivateKey eccKey, Certificate[] eccChain, PrivateKey mldsaKey,
                                      Certificate[] mldsaChain, String tsaUrl,
                                      String eccAlgorithm) implements IExternalSignatureContainer {

        @Override
            public void modifySigningDictionary(PdfDictionary signDic) {
                // Dùng standard Filter/SubFilter → phần mềm cũ nhận ra và verify ECC bình thường
                signDic.put(PdfName.Filter, PdfName.Adobe_PPKLite);
                signDic.put(PdfName.SubFilter, PdfName.Adbe_pkcs7_detached);
            }

            @Override
            public byte[] sign(InputStream rangeStream) throws GeneralSecurityException {
                try {
                    byte[] signedContent = Streams.readAll(rangeStream);
                    log.debug("CmsHybridContainer.sign: contentLen={}", signedContent.length);

                    List<X509Certificate> certList = new ArrayList<>();
                    for (Certificate c : eccChain) if (c instanceof X509Certificate x) certList.add(x);
                    for (Certificate c : mldsaChain) if (c instanceof X509Certificate x) certList.add(x);
                    JcaCertStore certStore = new JcaCertStore(certList);

                    ContentSigner eccSigner = new JcaContentSignerBuilder(eccAlgorithm)
                            .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                            .build(eccKey);

                    SignerInfoGenerator eccSig = new JcaSignerInfoGeneratorBuilder(
                            new JcaDigestCalculatorProviderBuilder()
                                    .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                                    .build())
                            .build(eccSigner, (X509Certificate) eccChain[0]);

                    CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
                    gen.addSignerInfoGenerator(eccSig);
                    gen.addCertificates(certStore);

                    CMSSignedData cmsData = gen.generate(
                            new CMSProcessableByteArray(signedContent), false);

                    ContentSigner mldsaSigner = new JcaContentSignerBuilder("ML-DSA")
                            .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                            .build(mldsaKey);
                    mldsaSigner.getOutputStream().write(signedContent);
                    byte[] rawMldsaSig = mldsaSigner.getSignature();
                    log.debug("ML-DSA-44 raw signature size: {} bytes", rawMldsaSig.length);

                    Attribute mldsaAttr = new Attribute(
                            ML_DSA_44_ATTR_OID,
                            new DERSet(new DEROctetString(rawMldsaSig)));

                    Hashtable<ASN1ObjectIdentifier, Attribute> attrMap = new Hashtable<>();
                    attrMap.put(ML_DSA_44_ATTR_OID, mldsaAttr);

                    SignerInformation eccSi = cmsData.getSignerInfos().getSigners().iterator().next();
                    SignerInformation hybridSi = SignerInformation.replaceUnsignedAttributes(
                            eccSi, new AttributeTable(attrMap));

                    CMSSignedData hybridCms = CMSSignedData.replaceSigners(
                            cmsData, new SignerInformationStore(List.of(hybridSi)));

                    if (tsaUrl != null && !tsaUrl.isEmpty()) {
                        hybridCms = addTimestamp(hybridCms, tsaUrl);
                    }

                    byte[] result = hybridCms.getEncoded();
                    log.info("Hybrid CMS created: contentLen={} eccSig={}B mldsaSig={}B totalCms={}B",
                            signedContent.length, eccSi.getSignature().length,
                            rawMldsaSig.length, result.length);
                    return result;

                } catch (GeneralSecurityException e) {
                    throw e;
                } catch (Exception e) {
                    throw new GeneralSecurityException("Hybrid CMS signing failed: " + e.getMessage(), e);
                }
            }

            private CMSSignedData addTimestamp(CMSSignedData signedData, String tsaUrl) {
                try {
                    SignerInformation si = signedData.getSignerInfos().getSigners().iterator().next();
                    byte[] signature = si.getSignature();

                    TimeStampRequestGenerator tsaReqGen =
                            new TimeStampRequestGenerator();
                    tsaReqGen.setCertReq(true);
                    MessageDigest md = MessageDigest.getInstance("SHA-256");
                    TimeStampRequest tsaRequest = tsaReqGen.generate(
                            ASN1ObjectIdentifier.getInstance(
                                    NISTObjectIdentifiers.id_sha256),
                            md.digest(signature));

                    URL tsaEndpoint = new URL(tsaUrl);
                    HttpURLConnection conn =
                            (HttpURLConnection) tsaEndpoint.openConnection();
                    conn.setDoOutput(true);
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("Content-Type", "application/timestamp-query");
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(15000);
                    try (var out = conn.getOutputStream()) {
                        out.write(tsaRequest.getEncoded());
                    }
                    TimeStampResponse tsaResp;
                    try (var in = conn.getInputStream()) {
                        tsaResp = new TimeStampResponse(in.readAllBytes());
                    }
                    tsaResp.validate(tsaRequest);
                    TimeStampToken tsToken = tsaResp.getTimeStampToken();
                    if (tsToken == null) {
                        log.warn("TSA returned no token");
                        return signedData;
                    }

                    // Giữ lại ML-DSA attribute, thêm TSA attribute
                    Hashtable<ASN1ObjectIdentifier, Attribute> attrs = si.getUnsignedAttributes() != null
                            ? si.getUnsignedAttributes().toHashtable()
                            : new Hashtable<>();
                    attrs.put(
                            PKCSObjectIdentifiers.id_aa_signatureTimeStampToken,
                            new Attribute(
                                    PKCSObjectIdentifiers.id_aa_signatureTimeStampToken,
                                    new DERSet(ASN1Primitive.fromByteArray(
                                            tsToken.getEncoded()))));

                    return CMSSignedData.replaceSigners(signedData, new SignerInformationStore(
                            List.of(SignerInformation.replaceUnsignedAttributes(
                                    si, new AttributeTable(attrs)))));

                } catch (Exception e) {
                    log.warn("Failed to add timestamp to hybrid CMS: {}", e.getMessage());
                    return signedData;
                }
            }
        }
}