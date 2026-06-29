# qSignPDF

Ứng dụng ký số tài liệu PDF hỗ trợ **mật mã hậu lượng tử (Post-Quantum Cryptography)**,
được xây dựng theo kiến trúc lai (Catalyst-style Hybrid) kết hợp thuật toán **ML-DSA-44**
(NIST FIPS 204) và **ECC / RSA** truyền thống.

## Tính năng

- **Ký PQC Only** — ký bằng ML-DSA-44 (hậu lượng tử thuần túy).
- **Ký Traditional Only** — ký bằng ECC (ECDSA) hoặc RSA.
- **Ký Hybrid (Catalyst-style)** — một trường chữ ký duy nhất chứa cả ECC lẫn
  ML-DSA-44 nhúng trong `unsignedAttrs` của CMS SignerInfo.
- Xác thực chữ ký: kiểm tra toàn vẹn CMS, hiệu lực chứng thư, chuỗi tin cậy.
- Hỗ trợ chứng thư **Catalyst hybrid** (một chứng thư chứa cả hai khóa công khai EC
  và ML-DSA qua extension `SubjectAltPublicKeyInfo`, OID 2.5.29.72).
- Giao diện người dùng JavaFX.
- Tùy chọn đóng dấu thời gian (TSA).

## Yêu cầu

| Thành phần | Phiên bản tối thiểu |
|------------|---------------------|
| Java (JDK) | 21 |
| Maven | 3.9+ (hoặc dùng `./mvnw` đi kèm) |
| BouncyCastle | 1.83 (bcprov-jdk18on, bcpkix-jdk18on) |
| iText | 9.5.0 |
| JavaFX | 21.0.9 |

> **Lưu ý:** File keystore `.p12` phải chứa ít nhất một cặp khóa với alias `ecc`
> (khóa truyền thống) và/hoặc `ml-dsa` (khóa hậu lượng tử) tùy theo chế độ ký.

## Cài đặt và biên dịch

```bash
# Clone dự án
git clone <repository-url>
cd qSignPDF

# Biên dịch (bỏ qua test)
./mvnw clean package -DskipTests

# Biên dịch kèm chạy kiểm thử
./mvnw clean package
```

## Chạy ứng dụng

```bash
./mvnw javafx:run
```

Hoặc chạy trực tiếp từ file JAR đã đóng gói:

```bash
java -jar target/qSignPDF-1.0-SNAPSHOT.jar
```

## Chạy kiểm thử

```bash
# Chạy toàn bộ test
./mvnw test

# Chạy một test class cụ thể
./mvnw test -Dtest="HybridSigningTest"

# Chạy một test case cụ thể
./mvnw test -Dtest="HybridSigningTest#testEccOnlyVerification"
```

> Các test yêu cầu file `p12/bachns.p12` tồn tại ở thư mục gốc dự án với mật khẩu `123456`.

## Cấu trúc dự án

```
qSignPDF/
├── p12/                        # File keystore P12 (khóa ký)
├── samples/                    # PDF mẫu để thử nghiệm
├── src/
│   ├── main/
│   │   ├── java/org/vgca/qsignpdf/
│   │   │   ├── app/            # Entry point JavaFX
│   │   │   ├── config/         # AppConfig, ConfigService
│   │   │   ├── model/          # SigningMode, VerificationResult, ...
│   │   │   ├── service/        # SignatureService, SignatureVerifier, SignatureExtractor
│   │   │   └── ui/             # Các controller JavaFX
│   │   └── resources/
│   │       └── statics/        # Tài nguyên tĩnh (sample.pdf, ảnh logo, ...)
│   └── test/                   # Unit test (JUnit 5)
└── pom.xml
```

## Chế độ ký số

| Chế độ | Mô tả |
|--------|-------|
| `PQC_ONLY` | Chỉ tạo chữ ký ML-DSA-44; tên trường: `Signature_MLDSA` |
| `TRADITIONAL_ONLY` | Chỉ tạo chữ ký ECC/RSA; tên trường: `Signature_TRAD` |
| `HYBRID` | Tạo một trường duy nhất `Signature_HYBRID` với ECC là chữ ký chính và ML-DSA nhúng trong `unsignedAttrs` (Catalyst-style) |
