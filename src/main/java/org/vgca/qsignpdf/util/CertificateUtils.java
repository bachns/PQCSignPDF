package org.vgca.qsignpdf.util;

public final class CertificateUtils {

    private CertificateUtils() {

    }

    public static String extractCommonName(String subject) {
        if (subject == null || subject.isEmpty()) {
            return "N/A";
        }

        String[] parts = subject.split(",");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.startsWith("CN=")) {
                return trimmed.substring(3);
            }
        }
        return "N/A";
    }
}