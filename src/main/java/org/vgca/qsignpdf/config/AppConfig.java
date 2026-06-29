package org.vgca.qsignpdf.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.vgca.qsignpdf.model.SigningMode;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppConfig {
    private String trustStorePath;
    private String trustStorePassword;
    private String intermediateCertStorePath;
    private String intermediateCertStorePassword;
    private String keyStorePath;
    private String keyStorePassword;
    private String imagePath;
    @Builder.Default
    private String tsaUrl = "http://tsa.ca.gov.vn";
    @Builder.Default
    private boolean tsaEnabled = false;
    @Builder.Default
    private boolean verifyTsa = false;
    @Builder.Default
    private boolean ocspEnabled = false;
    @Builder.Default
    private boolean crlEnabled = false;

    /** Chế độ ký số: PQC_ONLY, TRADITIONAL_ONLY hoặc HYBRID */
    @Builder.Default
    private SigningMode signingMode = SigningMode.PQC_ONLY;

    /** Alias của khóa PQC (ML-DSA) trong file keystore P12 */
    @Builder.Default
    private String pqcAlias = "ml-dsa";

    /** Alias của khóa truyền thống (ECC/RSA) trong file keystore P12 */
    @Builder.Default
    private String traditionalAlias = "ecc";
}

