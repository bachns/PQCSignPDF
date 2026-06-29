package org.vgca.qsignpdf.service;

import com.itextpdf.forms.PdfAcroForm;
import com.itextpdf.forms.fields.PdfFormField;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.annot.PdfWidgetAnnotation;
import com.itextpdf.kernel.pdf.PdfArray;
import com.itextpdf.signatures.PdfSignature;
import com.itextpdf.signatures.SignatureUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.vgca.qsignpdf.model.SignatureInfo;
import org.vgca.qsignpdf.model.SignatureInfo.SignatureInfoBuilder;
import org.vgca.qsignpdf.model.VerificationResult;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Trích xuất thông tin chữ ký số từ tài liệu PDF sử dụng iText 9.5.
 * Thay thế hoàn toàn Apache PDFBox trong quá trình đọc và phân tích AcroForm.
 */
public class SignatureExtractor {

    private SignatureExtractor() {
        throw new UnsupportedOperationException("Utility class");
    }

    private static final Logger LOG = LoggerFactory.getLogger(SignatureExtractor.class);

    /**
     * Trích xuất danh sách chữ ký số từ nội dung PDF (dạng byte[]).
     *
     * @param contentBytes Toàn bộ nội dung file PDF dưới dạng byte array
     * @return Danh sách {@link SignatureInfo} với thông tin chi tiết và kết quả xác thực
     */
    public static List<SignatureInfo> extract(byte[] contentBytes) {
        List<SignatureInfo> signatureInfoList = new ArrayList<>();
        if (contentBytes == null || contentBytes.length == 0) {
            return signatureInfoList;
        }

        try (PdfReader reader = new PdfReader(new ByteArrayInputStream(contentBytes));
             PdfDocument pdfDocument = new PdfDocument(reader)) {

            SignatureUtil signUtil = new SignatureUtil(pdfDocument);
            List<String> sigNames = signUtil.getSignatureNames();

            if (sigNames.isEmpty()) {
                return signatureInfoList;
            }

            PdfAcroForm acroForm = PdfAcroForm.getAcroForm(pdfDocument, false);
            SignatureVerifier verifier = new SignatureVerifier(new CertificateValidator());

            for (int i = 0; i < sigNames.size(); i++) {
                String sigName = sigNames.get(i);

                PdfSignature pdfSig = signUtil.getSignature(sigName);
                if (pdfSig == null) {
                    continue;
                }

                // Trích xuất metadata từ PdfSignature dictionary
                SignatureInfoBuilder builder = extractSignatureInfo(pdfSig, sigName);
                builder.index(i);

                // Trích xuất vị trí vùng chữ ký và số trang từ widget AcroForm
                if (acroForm != null) {
                    PdfFormField field = acroForm.getField(sigName);
                    if (field != null) {
                        List<PdfWidgetAnnotation> widgets = field.getWidgets();
                        if (widgets != null && !widgets.isEmpty()) {
                            PdfWidgetAnnotation widget = widgets.getFirst();

                            // Vùng chữ ký (PDF bottom-left coords)
                            com.itextpdf.kernel.geom.Rectangle rect =
                                    widget.getRectangle().toRectangle();
                            if (rect != null) {
                                builder.region(new float[]{
                                        rect.getX(),
                                        rect.getY(),
                                        rect.getWidth(),
                                        rect.getHeight()
                                });
                            }

                            // Số trang (0-based để phù hợp với UI)
                            try {
                                com.itextpdf.kernel.pdf.PdfPage page = widget.getPage();
                                if (page != null) {
                                    int pageNum = pdfDocument.getPageNumber(page) - 1; // 0-based
                                    builder.pageNumber(pageNum);
                                }
                            } catch (Exception e) {
                                LOG.warn("Could not determine page number for signature: {}", sigName);
                            }
                        }
                    }
                }

                // Kiểm tra tính toàn vẹn: chữ ký có bao phủ toàn bộ tài liệu không
                boolean coversWholeDoc = signUtil.signatureCoversWholeDocument(sigName);
                if (!coversWholeDoc) {
                    LOG.warn("Signature '{}' does NOT cover the whole document.", sigName);
                }

                // Xác thực chữ ký bằng Bouncy Castle qua SignatureVerifier
                try {
                    // Lấy CMS bytes và byte range để truyền vào verifier
                    byte[] cmsBytes = pdfSig.getContents().getValueBytes();
                    byte[] signedContent = extractSignedContent(contentBytes, pdfSig.getByteRange());
                    VerificationResult result = verifier.verifySignature(signedContent, cmsBytes, coversWholeDoc);
                    builder.verificationResult(result);
                } catch (Exception e) {
                    LOG.error("Failed to verify signature '{}'", sigName, e);
                }

                signatureInfoList.add(builder.build());
            }

        } catch (Exception e) {
            LOG.error("Failed to extract signatures from PDF", e);
        }

        return signatureInfoList;
    }

    /**
     * Tái tạo nội dung đã được ký (signed content) từ byte range của chữ ký.
     * Byte range có dạng [offset1, length1, offset2, length2].
     */
    private static byte[] extractSignedContent(byte[] contentBytes, PdfArray byteRange) {
        if (byteRange == null || byteRange.size() < 4) {
            return contentBytes;
        }
        int offset1 = byteRange.getAsNumber(0).intValue();
        int length1 = byteRange.getAsNumber(1).intValue();
        int offset2 = byteRange.getAsNumber(2).intValue();
        int length2 = byteRange.getAsNumber(3).intValue();

        byte[] signedContent = new byte[length1 + length2];
        System.arraycopy(contentBytes, offset1, signedContent, 0, length1);
        System.arraycopy(contentBytes, offset2, signedContent, length1, length2);
        return signedContent;
    }

    private static SignatureInfoBuilder extractSignatureInfo(PdfSignature sig, String sigName) {
        SignatureInfoBuilder builder = SignatureInfo.builder();
        builder.name(sig.getName() != null ? sig.getName() : sigName);
        builder.reason(sig.getReason());
        builder.location(sig.getLocation());
        builder.filter(sig.getPdfObject().getAsName(com.itextpdf.kernel.pdf.PdfName.Filter) != null
                ? sig.getPdfObject().getAsName(com.itextpdf.kernel.pdf.PdfName.Filter).getValue() : null);
        builder.subFilter(sig.getSubFilter() != null ? sig.getSubFilter().getValue() : null);

        // Parse date string nếu có
        com.itextpdf.kernel.pdf.PdfString dateStr = sig.getDate();
        if (dateStr != null) {
            try {
                java.util.Calendar cal = com.itextpdf.kernel.pdf.PdfDate.decode(dateStr.toString());
                builder.signDate(cal);
            } catch (Exception ignored) {
                // Không parse được ngày, để null
            }
        }

        return builder;
    }
}