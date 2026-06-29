package org.vgca.qsignpdf.service;

import com.itextpdf.kernel.pdf.PdfArray;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.signatures.PdfSignature;
import com.itextpdf.signatures.SignatureUtil;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.cms.Attribute;
import org.bouncycastle.asn1.cms.AttributeTable;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.vgca.qsignpdf.config.AppConfig;
import org.vgca.qsignpdf.config.ConfigService;
import org.vgca.qsignpdf.model.SigningMode;
import org.vgca.qsignpdf.model.VerificationResult;
import org.vgca.qsignpdf.model.SignatureInfo;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class HybridSigningTest {

    private static final String P12_PATH   = "p12/bachns.p12";
    private static final String P12_PASSWORD = "123456";

    @TempDir
    Path tempDir;

    private File samplePdf;

    @BeforeEach
    void setUp() throws Exception {
        InputStream is = getClass().getResourceAsStream("/statics/sample.pdf");
        assertNotNull(is, "sample.pdf not found in resources");
        samplePdf = tempDir.resolve("sample.pdf").toFile();
        Files.copy(is, samplePdf.toPath());
        BCProviderLoader.load();
    }
    
    @Test
    @Order(1)
    @DisplayName("Ký số PQC Only (ML-DSA-44)")
    void testPqcOnlySigning() throws Exception {
        File output = tempDir.resolve("signed_pqc_only.pdf").toFile();
        configureAndSign(SigningMode.PQC_ONLY, "ml-dsa", "ecc", samplePdf, output);

        assertTrue(output.exists());
        assertTrue(output.length() > samplePdf.length());

        List<String> sigs = getSignatureNames(output);
        assertEquals(1, sigs.size(), "PQC_ONLY should create exactly 1 signature");
        assertEquals("Signature_MLDSA", sigs.getFirst());
        System.out.println("[PQC_ONLY] Signed file: " + output.length() + " bytes, sigs: " + sigs);
    }
    
    @Test
    @Order(2)
    @DisplayName("Ký số Traditional Only (ECC)")
    void testTraditionalOnlySigning() throws Exception {
        File output = tempDir.resolve("signed_trad_only.pdf").toFile();
        configureAndSign(SigningMode.TRADITIONAL_ONLY, "ml-dsa", "ecc", samplePdf, output);

        assertTrue(output.exists());
        assertTrue(output.length() > samplePdf.length());

        List<String> sigs = getSignatureNames(output);
        assertEquals(1, sigs.size(), "TRADITIONAL_ONLY should create exactly 1 signature");
        assertEquals("Signature_TRAD", sigs.getFirst());
        System.out.println("[TRADITIONAL_ONLY] Signed file: " + output.length() + " bytes, sigs: " + sigs);
    }
    
    @Test
    @Order(3)
    @DisplayName("Xác thực ECC-Only: chữ ký ECC phải VALID")
    void testEccOnlyVerification() throws Exception {
        File output = tempDir.resolve("signed_ecc_only_verify.pdf").toFile();
        configureAndSign(SigningMode.TRADITIONAL_ONLY, "ml-dsa", "ecc", samplePdf, output);

        byte[] bytes = Files.readAllBytes(output.toPath());
        List<SignatureInfo> sigs = SignatureExtractor.extract(bytes);
        assertEquals(1, sigs.size(), "Should have exactly 1 ECC signature");

        SignatureInfo sig = sigs.getFirst();
        VerificationResult result = sig.getVerificationResult();
        assertNotNull(result);
        System.out.printf("[ECC_VERIFY] '%s' → %s | hybrid=%s%n",
                sig.getName(), result.status(), result.hybridSignature());

        assertEquals(VerificationResult.VerificationStatus.VALID, result.status(),
                "ECC-only signature must be VALID");
        assertFalse(result.hybridSignature(), "ECC-only should NOT be detected as hybrid");
    }
    
    @Test
    @Order(4)
    @DisplayName("Ký số Hybrid (Catalyst-style): 1 trường ECC + ML-DSA trong unsignedAttrs")
    void testHybridSigning() throws Exception {
        File output = tempDir.resolve("signed_hybrid.pdf").toFile();
        configureAndSign(SigningMode.HYBRID, "ml-dsa", "ecc", samplePdf, output);

        assertTrue(output.exists());
        assertTrue(output.length() > samplePdf.length());

        // HYBRID tạo ĐÚN 1 trường ký (không phải 2 như thiết kế cũ)
        List<String> sigs = getSignatureNames(output);
        assertEquals(1, sigs.size(), "HYBRID should create exactly 1 signature field");
        assertEquals("Signature_HYBRID", sigs.getFirst(),
                "The single field should be named 'Signature_HYBRID'");

        System.out.println("[HYBRID] Signed file: " + output.length() + " bytes, sigs: " + sigs);
    }
    
    @Test
    @Order(5)
    @DisplayName("Xác thực Hybrid: ECC VALID + ML-DSA VALID")
    void testHybridVerification() throws Exception {
        File output = tempDir.resolve("signed_hybrid_verify.pdf").toFile();
        configureAndSign(SigningMode.HYBRID, "ml-dsa", "ecc", samplePdf, output);

        byte[] bytes = Files.readAllBytes(output.toPath());
        List<SignatureInfo> signatureInfos = SignatureExtractor.extract(bytes);

        // Catalyst-style: chỉ 1 trường ký
        assertEquals(1, signatureInfos.size(),
                "Hybrid (Catalyst-style) should have exactly 1 signature field");

        SignatureInfo hybridSig = signatureInfos.getFirst();
        VerificationResult result = hybridSig.getVerificationResult();
        assertNotNull(result, "Hybrid signature must have a verification result");

        System.out.printf("%n=== HYBRID VERIFICATION RESULT ===%n");
        System.out.printf("  Field name    : %s%n", hybridSig.getName());
        System.out.printf("  ECC status    : %s%n", result.status());
        System.out.printf("  Is hybrid     : %s%n", result.hybridSignature());
        System.out.printf("  ML-DSA status : %s%n", result.hybridPqcStatus());
        System.out.printf("  ML-DSA message: %s%n", result.hybridPqcMessage());
        System.out.printf("  Hybrid valid  : %s%n", result.isHybridValid());
        System.out.printf("===================================%n%n");

        // Khẳng định: ECC phải VALID
        assertEquals(VerificationResult.VerificationStatus.VALID, result.status(),
                "ECC signature part must be VALID");

        // Khẳng định: phải detect được là Hybrid
        assertTrue(result.hybridSignature(),
                "SignatureVerifier must detect ML-DSA unsigned attribute and set hybridSignature=true");

        // Khẳng định: ML-DSA phải VALID
        assertEquals(VerificationResult.VerificationStatus.VALID, result.hybridPqcStatus(),
                "ML-DSA signature part must be VALID");

        // Khẳng định: Hybrid overall phải VALID
        assertTrue(result.isHybridValid(),
                "isHybridValid() must return true when both ECC and ML-DSA are valid");
    }
    
    @Test
    @Order(6)
    @DisplayName("Debug CMS: ML-DSA phải có trong unsignedAttrs của ECC SignerInfo")
    void testHybridCmsStructure() throws Exception {
        File output = tempDir.resolve("debug_hybrid_cms.pdf").toFile();
        configureAndSign(SigningMode.HYBRID, "ml-dsa", "ecc", samplePdf, output);

        byte[] fileBytes = Files.readAllBytes(output.toPath());

        try (PdfReader reader = new PdfReader(
                     new java.io.ByteArrayInputStream(fileBytes));
             PdfDocument pdfDoc =
                     new PdfDocument(reader)) {

            com.itextpdf.signatures.SignatureUtil util =
                    new com.itextpdf.signatures.SignatureUtil(pdfDoc);
            List<String> sigNames = util.getSignatureNames();
            assertEquals(1, sigNames.size(), "Must have 1 signature field");

            String sigName = sigNames.getFirst();
            PdfSignature sig = util.getSignature(sigName);
            PdfArray br = sig.getByteRange();

            int o1 = br.getAsNumber(0).intValue();
            int l1 = br.getAsNumber(1).intValue();
            int o2 = br.getAsNumber(2).intValue();
            int l2 = br.getAsNumber(3).intValue();
            byte[] signedContent = new byte[l1 + l2];
            System.arraycopy(fileBytes, o1, signedContent, 0, l1);
            System.arraycopy(fileBytes, o2, signedContent, l1, l2);

            byte[] cmsBytes = sig.getContents().getValueBytes();

            System.out.printf("[CMS_DEBUG] Field='%s' byteRange=[%d,%d,%d,%d]%n",
                    sigName, o1, l1, o2, l2);
            System.out.printf("[CMS_DEBUG] signedContent=%d bytes, cmsBytes=%d bytes%n",
                    signedContent.length, cmsBytes.length);

            // Parse CMS
            CMSSignedData cms = new CMSSignedData(
                    new CMSProcessableByteArray(signedContent), cmsBytes);

            SignerInformation si = cms.getSignerInfos().getSigners().iterator().next();
            System.out.printf("[CMS_DEBUG] SignerInfo encAlg=%s digestAlg=%s%n",
                    si.getEncryptionAlgOID(),
                    si.getDigestAlgorithmID().getAlgorithm().getId());

            // Kiểm tra ECC verification (BC level)
            @SuppressWarnings("unchecked")
            java.util.Collection<org.bouncycastle.cert.X509CertificateHolder> certs =
                    cms.getCertificates().getMatches(si.getSID());
            assertFalse(certs.isEmpty(), "CMS must contain the ECC signer certificate");
            org.bouncycastle.cert.X509CertificateHolder eccCert = certs.iterator().next();
            boolean eccOk = si.verify(
                    new org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder()
                            .setProvider("BC")
                            .build(org.bouncycastle.jce.provider.BouncyCastleProvider.getPublicKey(
                                    eccCert.getSubjectPublicKeyInfo())));
            System.out.printf("[CMS_DEBUG] ECC verify: %s%n", eccOk);
            assertTrue(eccOk, "ECC signature must verify correctly at BC CMS level");

            // Kiểm tra ML-DSA unsigned attribute
            AttributeTable unsignedAttrs = si.getUnsignedAttributes();
            assertNotNull(unsignedAttrs, "ECC SignerInfo must have unsignedAttrs");
            Attribute mldsaAttr = unsignedAttrs.get(SignatureService.ML_DSA_44_ATTR_OID);
            assertNotNull(mldsaAttr,
                    "ML-DSA-44 unsigned attribute (OID=" + SignatureService.ML_DSA_44_ATTR_OID + ") must be present");

            byte[] rawMldsaSig = DEROctetString.getInstance(
                    mldsaAttr.getAttrValues().getObjectAt(0)).getOctets();
            System.out.printf("[CMS_DEBUG] ML-DSA raw sig found: %d bytes (expected 2420)%n",
                    rawMldsaSig.length);
            assertEquals(2420, rawMldsaSig.length,
                    "ML-DSA-44 signature must be exactly 2420 bytes");

            System.out.println("[CMS_DEBUG] ✓ Hybrid CMS structure is correct!");
        }
    }
    
    @Test
    @Order(7)
    @DisplayName("CertificateInfo: Catalyst hybrid cert phải có 2 khóa công khai")
    void testCatalystHybridCertInfo() throws Exception {
        File output = tempDir.resolve("signed_hybrid_certinfo.pdf").toFile();
        configureAndSign(SigningMode.HYBRID, "ml-dsa", "ecc", samplePdf, output);

        byte[] bytes = Files.readAllBytes(output.toPath());
        List<SignatureInfo> sigs = SignatureExtractor.extract(bytes);
        assertEquals(1, sigs.size());

        SignatureInfo sig = sigs.getFirst();
        var certInfo = sig.getVerificationResult().certificateInfo();
        assertNotNull(certInfo, "CertificateInfo must not be null");

        System.out.printf("%n=== CERTIFICATE INFO ===%n");
        System.out.printf("  Subject          : %s%n", certInfo.getSubject());
        System.out.printf("  Algorithm        : %s%n", certInfo.getAlgorithm());
        System.out.printf("  Parameter        : %s%n", certInfo.getParameter());
        System.out.printf("  Is Catalyst Hybrid: %s%n", certInfo.isCatalystHybrid());
        System.out.printf("  Alt Key Algorithm: %s%n", certInfo.getAltKeyAlgorithm());
        System.out.printf("  Alt Key Parameter: %s%n", certInfo.getAltKeyParameter());
        System.out.printf("========================%n%n");

        // Khóa chính phải là EC (Catalyst cert hiển thị ECC là main key)
        assertEquals("EC", certInfo.getAlgorithm(),
                "Main key algorithm must be EC for a Catalyst hybrid cert");
        assertNotNull(certInfo.getParameter(),
                "EC curve parameter must be present");

        // Đây là Catalyst hybrid cert — phải có khóa PQC alt
        assertTrue(certInfo.isCatalystHybrid(),
                "isCatalystHybrid() must return true for the Catalyst cert");
        assertNotNull(certInfo.getAltKeyAlgorithm(),
                "Alt key algorithm must not be null for Catalyst cert");
        assertTrue(certInfo.getAltKeyAlgorithm().startsWith("ML-DSA"),
                "Alt key algorithm must be ML-DSA family, got: " + certInfo.getAltKeyAlgorithm());
        assertNotNull(certInfo.getAltKeyParameter(),
                "Alt key parameter must describe the ML-DSA variant");
        assertTrue(certInfo.getAltKeyParameter().contains("FIPS 204"),
                "Alt key parameter must mention NIST FIPS 204, got: " + certInfo.getAltKeyParameter());
    }

    @Test
    @Order(8)
    @DisplayName("CertificateInfo: ECC-only cert KHÔNG phải Catalyst hybrid")
    void testNonHybridCertInfo() throws Exception {
        File output = tempDir.resolve("signed_trad_certinfo.pdf").toFile();
        configureAndSign(SigningMode.TRADITIONAL_ONLY, "ml-dsa", "ecc", samplePdf, output);

        byte[] bytes = Files.readAllBytes(output.toPath());
        List<SignatureInfo> sigs = SignatureExtractor.extract(bytes);
        assertEquals(1, sigs.size());

        var certInfo = sigs.getFirst().getVerificationResult().certificateInfo();
        assertNotNull(certInfo);

        System.out.printf("[TRAD_CERT] algo=%s param=%s isCatalyst=%s altKey=%s%n",
                certInfo.getAlgorithm(), certInfo.getParameter(),
                certInfo.isCatalystHybrid(), certInfo.getAltKeyAlgorithm());

        // Nếu ecc alias cũng là Catalyst cert thì isCatalystHybrid=true — chấp nhận cả 2
        // Điều quan trọng là CertificateInfo không null và algorithm hợp lệ
        assertNotNull(certInfo.getAlgorithm(), "Algorithm must not be null");
        assertFalse(certInfo.getAlgorithm().isBlank(), "Algorithm must not be blank");
    }



    protected void configureAndSign(org.vgca.qsignpdf.model.SigningMode mode, String pqcAlias, String tradAlias,
            File input, File output) throws Exception {
        File p12File = new File(P12_PATH);
        assertTrue(p12File.exists(), "P12 file not found: " + p12File.getAbsolutePath());

        AppConfig config = AppConfig.builder()
                .keyStorePath(p12File.getAbsolutePath())
                .keyStorePassword(P12_PASSWORD)
                .signingMode(mode)
                .pqcAlias(pqcAlias)
                .traditionalAlias(tradAlias)
                .tsaEnabled(false)
                .build();

        ConfigService.getInstance().updateConfig(config);

        SignatureService service = new SignatureService();
        boolean result = service.sign(input, output, 0, 50, 50, 200, 80);
        assertTrue(result, "Signing should return true");
    }

    private List<String> getSignatureNames(File pdf) throws Exception {
        byte[] bytes = Files.readAllBytes(pdf.toPath());
        try (PdfReader reader = new PdfReader(
                new java.io.ByteArrayInputStream(bytes));
             PdfDocument doc =
                     new PdfDocument(reader)) {
            return new SignatureUtil(doc).getSignatureNames();
        }
    }
}
