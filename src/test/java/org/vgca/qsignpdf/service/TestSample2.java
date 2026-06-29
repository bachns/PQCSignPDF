package org.vgca.qsignpdf.service;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import org.vgca.qsignpdf.model.SignatureInfo;

public class TestSample2 {
    public static void main(String[] args) throws Exception {
        System.out.println("TESTING SAMPLE 2");
        File signedPdf = new File("samples/sample2_signed.pdf");
        if (!signedPdf.exists()) {
            System.err.println("File not found: " + signedPdf.getAbsolutePath());
            return;
        }

        byte[] bytes = Files.readAllBytes(signedPdf.toPath());
        System.out.println("Read bytes: " + bytes.length);

        List<SignatureInfo> sigs = SignatureExtractor.extract(bytes);
        System.out.println("Extracted signatures: " + sigs.size());

        for (SignatureInfo sig : sigs) {
            System.out.println("Name: " + sig.getName());
            System.out.println("Status: " + sig.getVerificationResult().status());
            System.out.println("Message: " + sig.getVerificationResult().message());
            System.out.println("Hybrid: " + sig.getVerificationResult().hybridSignature());
            System.out.println("PQC Status: " + sig.getVerificationResult().hybridPqcStatus());
            System.out.println("Hybrid Valid: " + sig.getVerificationResult().isHybridValid());
        }
    }
}
