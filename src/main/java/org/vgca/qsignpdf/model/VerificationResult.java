package org.vgca.qsignpdf.model;

import lombok.Getter;

/**
 * Kết quả xác thực chữ ký số PDF.
 * <p>
 * Đối với chữ ký lai (hybrid), {@code hybridPqcStatus} chứa trạng thái xác thực
 * chữ ký ML-DSA được nhúng trong {@code unsignedAttrs} của ECC SignerInfo.
 * Chữ ký lai chỉ hợp lệ khi CẢ HAI {@code status} (ECC) VÀ {@code hybridPqcStatus}
 * (ML-DSA) đều là {@code VALID}.
 */
public record VerificationResult(
        VerificationStatus status,
        String message,
        String digestAlgorithm,
        String signatureAlgorithm,
        CertificateInfo certificateInfo,
        TsaInfo tsaInfo,
        boolean hybridSignature,
        VerificationStatus hybridPqcStatus,
        String hybridPqcMessage) {

    /**
     * Constructor tương thích ngược — không có thông tin hybrid.
     */
    public VerificationResult(VerificationStatus status, String message,
            String digestAlgorithm, String signatureAlgorithm,
            CertificateInfo certificateInfo, TsaInfo tsaInfo) {
        this(status, message, digestAlgorithm, signatureAlgorithm,
                certificateInfo, tsaInfo, false, null, null);
    }

    public boolean isValid() {
        return status == VerificationStatus.VALID;
    }

    /**
     * Chữ ký lai chỉ hợp lệ khi CẢ ECC lẫn ML-DSA đều valid.
     */
    public boolean isHybridValid() {
        return hybridSignature
                && status == VerificationStatus.VALID
                && hybridPqcStatus == VerificationStatus.VALID;
    }

    @Getter
    public enum VerificationStatus {
        VALID("Xác thực thành công"),
        INVALID("Xác thực thất bại"),
        CERTIFICATE_EXPIRED("Chứng thư số hết hạn"),
        CERTIFICATE_NOT_YET_VALID("Chứng thư số chưa có hiệu lực"),
        UNTRUSTED("Chứng thư số không tin cậy"),
        DOCUMENT_MODIFIED("Tài liệu đã bị thay đổi"),
        ERROR("Không thể xác thực chữ ký");

        private final String description;

        VerificationStatus(String description) {
            this.description = description;
        }
    }
}
