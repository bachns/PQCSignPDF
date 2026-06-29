package org.vgca.qsignpdf.model;

/**
 * Chế độ ký số:
 * <ul>
 *   <li>{@link #PQC_ONLY} - Chỉ ký bằng thuật toán hậu lượng tử (ML-DSA-44)</li>
 *   <li>{@link #TRADITIONAL_ONLY} - Chỉ ký bằng thuật toán truyền thống (ECC hoặc RSA)</li>
 *   <li>{@link #HYBRID} - Ký lai: ML-DSA trước, sau đó ECC/RSA (tạo 2 chữ ký)</li>
 * </ul>
 */
public enum SigningMode {

    PQC_ONLY("Chỉ ký PQC (ML-DSA-44)"),
    TRADITIONAL_ONLY("Chỉ ký truyền thống (ECC/RSA)"),
    HYBRID("Ký lai (ML-DSA + ECC/RSA)");

    private final String displayName;

    SigningMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
