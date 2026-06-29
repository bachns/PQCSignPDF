package org.vgca.qsignpdf.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.vgca.qsignpdf.model.SignatureInfo;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class SamplePdfTest extends HybridSigningTest {

    @Test
    void testSample2(@TempDir Path tempDir) throws Exception {
        File input = new File("samples/sample2.pdf");
        File output = tempDir.resolve("sample2_hybrid.pdf").toFile();
        
        System.out.println("Processing: " + input.getAbsolutePath());
        
        try {
            configureAndSign(org.vgca.qsignpdf.model.SigningMode.HYBRID, "ml-dsa", "ecc", input, output);
            
            byte[] bytes = Files.readAllBytes(output.toPath());
            List<SignatureInfo> sigs = SignatureExtractor.extract(bytes);
            
            System.out.println("Extracted " + sigs.size() + " signatures.");
            for (SignatureInfo sig : sigs) {
                System.out.println("Status: " + sig.getVerificationResult().status());
                System.out.println("Message: " + sig.getVerificationResult().message());
                System.out.println("Hybrid: " + sig.getVerificationResult().hybridSignature());
                System.out.println("Hybrid Status: " + sig.getVerificationResult().hybridPqcStatus());
                System.out.println("Hybrid valid: " + sig.getVerificationResult().isHybridValid());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
