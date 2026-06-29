package org.vgca.qsignpdf.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Thông tin chứng thư số X.509.
 * <p>
 * Với chứng thư số lai kiểu Catalyst, cert có 2 khóa công khai:
 * <ul>
 *   <li><b>Khóa chính (subject key):</b> {@code algorithm} + {@code parameter} — thường là ECC</li>
 *   <li><b>Khóa phụ PQC (SubjectAltPublicKeyInfo):</b> {@code altKeyAlgorithm} + {@code altKeyParameter} — ML-DSA-44</li>
 * </ul>
 * Nếu {@code altKeyAlgorithm} không null thì đây là Catalyst hybrid cert.
 */
@Getter
@Builder
public class CertificateInfo {

    // ── Thông tin định danh ──────────────────────────────────────
    private String subject;
    private String issuer;
    private String serialNumber;
    private String commonName;

    // ── Khóa công khai chính (traditional) ──────────────────────
    /** Tên thuật toán khóa chính, ví dụ: "EC", "RSA", "ML-DSA" */
    private String algorithm;
    /** Tham số khóa chính — đường cong (secp256r1), độ dài bit (2048), hay tên variant */
    private String parameter;

    // ── Khóa công khai phụ PQC (SubjectAltPublicKeyInfo — Catalyst hybrid cert) ──
    /** Tên thuật toán khóa PQC, ví dụ: "ML-DSA-44". Null nếu không phải Catalyst cert. */
    private String altKeyAlgorithm;
    /** Tham số khóa PQC, ví dụ: "ML-DSA-44 (NIST FIPS 204)" */
    private String altKeyParameter;

    // ── Thời gian hiệu lực ──────────────────────────────────────
    private Instant notBefore;
    private Instant notAfter;

    /** Trả về true nếu đây là Catalyst hybrid cert (có khóa PQC alt). */
    public boolean isCatalystHybrid() {
        return altKeyAlgorithm != null && !altKeyAlgorithm.isBlank();
    }

    public boolean isValidAt(Instant instant) {
        return !instant.isBefore(notBefore) && !instant.isAfter(notAfter);
    }
}