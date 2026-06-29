package org.vgca.qsignpdf.ui.common;

import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Paint;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.materialdesign2.MaterialDesignA;
import org.kordamp.ikonli.materialdesign2.MaterialDesignC;
import org.kordamp.ikonli.materialdesign2.MaterialDesignL;
import org.vgca.qsignpdf.model.CertificateInfo;
import org.vgca.qsignpdf.model.SignatureInfo;
import org.vgca.qsignpdf.model.TsaInfo;
import org.vgca.qsignpdf.model.VerificationResult;
import org.vgca.qsignpdf.model.VerificationResult.VerificationStatus;
import org.vgca.qsignpdf.util.DateTimeUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SignaturePane extends VBox {

    private static final int ICON_SIZE = 16;
    private final TreeView<String> treeView;
    private final Map<SignatureInfo, TreeItem<String>> signatureInfoTreeItemMap = new HashMap<>();
    private final Map<TreeItem<String>, SignatureInfo> treeItemSignatureInfoMap = new HashMap<>();
    private final ObjectProperty<SignatureInfo> selectedSignature = new SimpleObjectProperty<>();

    public ObjectProperty<SignatureInfo> selectedSignatureProperty() {
        return selectedSignature;
    }

    public SignaturePane() {
        getStyleClass().add("tray");

        Label header = new Label("Bảng chữ ký số");
        header.getStyleClass().add("tray-header");

        treeView = new TreeView<>();
        treeView.setShowRoot(false);
        treeView.getStyleClass().add("signature-tree-view");
        VBox.setVgrow(treeView, Priority.ALWAYS);

        treeView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && treeItemSignatureInfoMap.containsKey(newVal)) {
                selectedSignature.set(treeItemSignatureInfoMap.get(newVal));
            }
        });

        getChildren().addAll(header, treeView);
    }

    public void setSignatures(List<SignatureInfo> signatures) {
        signatureInfoTreeItemMap.clear();
        treeItemSignatureInfoMap.clear();
        TreeItem<String> rootItem = new TreeItem<>("Danh sách chữ ký số");
        rootItem.setExpanded(true);

        if (signatures == null || signatures.isEmpty()) {
            addEmptySignatureNode(rootItem);
        } else {
            signatures.forEach(sigInfo -> addSignatureNode(rootItem, sigInfo));
        }

        treeView.setRoot(rootItem);
    }

    private void addEmptySignatureNode(TreeItem<String> parent) {
        TreeItem<String> noSignatureItem = new TreeItem<>("Không tìm thấy chữ ký số");
        parent.getChildren().add(noSignatureItem);
    }

    private void addSignatureNode(TreeItem<String> parent, SignatureInfo sigInfo) {
        VerificationResult verificationResult = sigInfo.getVerificationResult();
        if (verificationResult.status() == VerificationResult.VerificationStatus.ERROR) {
            TreeItem<String> errorItem = new TreeItem<>(verificationResult.message());
            parent.getChildren().add(errorItem);
        } else {
            CertificateInfo certInfo = sigInfo.getVerificationResult().certificateInfo();
            String sigName = (sigInfo.getName() != null) ? sigInfo.getName() : certInfo.getCommonName();
            TreeItem<String> signatureItem = new TreeItem<>(sigName);
            signatureItem.setExpanded(false);
            signatureItem.setGraphic(createIcon(verificationResult));
            addVerificationResult(signatureItem, verificationResult);
            addCertificateDetails(signatureItem, certInfo);
            addSignatureMetadata(signatureItem, sigInfo);
            addTsaInfo(signatureItem, verificationResult.tsaInfo());
            addFilterInformation(signatureItem, sigInfo);

            parent.getChildren().add(signatureItem);
            signatureInfoTreeItemMap.put(sigInfo, signatureItem);
            treeItemSignatureInfoMap.put(signatureItem, sigInfo);
        }

    }

    private FontIcon createIcon(VerificationResult verificationResult) {
        VerificationStatus status = verificationResult.status();

        // Chữ ký lai hợp lệ: dùng biểu tượng Shield với màu xanh dương đậm
        if (verificationResult.hybridSignature() && verificationResult.isHybridValid()) {
            FontIcon icon = new FontIcon(MaterialDesignC.CHECK_DECAGRAM);
            icon.setIconSize(ICON_SIZE);
            icon.setIconColor(Paint.valueOf("#1565c0"));
            return icon;
        }
        // Chữ ký lai nhưng ML-DSA thất bại: shield cảnh báo
        if (verificationResult.hybridSignature() &&
                verificationResult.hybridPqcStatus() != VerificationStatus.VALID) {
            FontIcon icon = new FontIcon(MaterialDesignL.LOCK_ALERT);
            icon.setIconSize(ICON_SIZE);
            icon.setIconColor(Paint.valueOf("#e67e22"));
            return icon;
        }
        return createIcon(status);
    }

    private FontIcon createIcon(VerificationStatus status) {
        switch (status) {
            case VALID: {
                FontIcon icon = new FontIcon(MaterialDesignC.CHECK_DECAGRAM);
                icon.setIconSize(ICON_SIZE);
                icon.setIconColor(Paint.valueOf("#2980b9"));
                return icon;
            }
            case INVALID, DOCUMENT_MODIFIED: {
                FontIcon icon = new FontIcon(MaterialDesignA.ALERT_CIRCLE);
                icon.setIconSize(ICON_SIZE);
                icon.setIconColor(Paint.valueOf("#c0392b"));
                return icon;
            }
            case UNTRUSTED, CERTIFICATE_EXPIRED, CERTIFICATE_NOT_YET_VALID: {
                FontIcon icon = new FontIcon(MaterialDesignA.ALERT);
                icon.setIconSize(ICON_SIZE);
                icon.setIconColor(Paint.valueOf("#e67e22"));
                return icon;
            }
            case ERROR: {
                FontIcon icon = new FontIcon(MaterialDesignC.CLOSE_CIRCLE);
                icon.setIconSize(ICON_SIZE);
                icon.setIconColor(Paint.valueOf("#c0392b"));
                return icon;
            }
            default:
                return null;
        }
    }

    private void addVerificationResult(TreeItem<String> parent, VerificationResult result) {
        TreeItem<String> resultValidation = new TreeItem<>("Kết quả xác thực: " +
                (result.isHybridValid() && result.isValid() ? "VALID" : "INVALID"));

        TreeItem<String> tradItem = new TreeItem<>("Xác thực truyền thống");
        tradItem.setExpanded(true);
        if (result.message() != null && !result.message().isBlank()) {
            TreeItem<String> tradStatus = new TreeItem<>("Trạng thái: " + result.status());
            tradStatus.setGraphic(createIcon(result.status()));
            tradItem.getChildren().add(tradStatus);
            tradItem.getChildren().add(new TreeItem<>("Chi tiết: " + result.status().getDescription()));
        }
        resultValidation.getChildren().add(tradItem);

        if (result.hybridSignature()) {
            TreeItem<String> hybridItem = new TreeItem<>("Xác thực hậu lượng tử");
            hybridItem.setExpanded(true);
            TreeItem<String> pqcStatus = new TreeItem<>("Trạng thái: " + result.hybridPqcStatus());
            pqcStatus.setGraphic(createIcon(result.hybridPqcStatus()));
            hybridItem.getChildren().add(pqcStatus);
            hybridItem.getChildren().add(new TreeItem<>("Chi tiết: " + result.hybridPqcStatus().getDescription()));
            resultValidation.getChildren().add(hybridItem);
        }

        parent.getChildren().add(resultValidation);
    }

    private void addCertificateDetails(TreeItem<String> parent, CertificateInfo certInfo) {
        if (certInfo == null) return;

        addOptionalItem(parent, "Chủ thể", certInfo.getSubject());
        addOptionalItem(parent, "Phát hành bởi", certInfo.getIssuer());
        addOptionalItem(parent, "Số serial", certInfo.getSerialNumber());

        // ── Khóa công khai chính (truyền thống) ────────────────────────
        if (certInfo.isCatalystHybrid()) {
            TreeItem<String> keysItem = new TreeItem<>("Chứng thư số lai");
            keysItem.setExpanded(true);

            String label = "Khóa truyền thống: " + certInfo.getAlgorithm();
            if (!certInfo.getParameter().isEmpty()) {
                label += "(" + certInfo.getParameter() + ")";
            }
            TreeItem<String> tradKeyItem = new TreeItem<>(label);
            keysItem.getChildren().add(tradKeyItem);

            TreeItem<String> pqcKeyItem = new TreeItem<>("Khóa hậu lượng tử: " + certInfo.getAltKeyAlgorithm());
            keysItem.getChildren().add(pqcKeyItem);

            parent.getChildren().add(keysItem);
        } else {
            addOptionalItem(parent, "Thuật toán", certInfo.getAlgorithm());
            if (!certInfo.getParameter().isEmpty()) {
                addOptionalItem(parent, paramLabel(certInfo.getAlgorithm()), certInfo.getParameter());
            }
        }

        if (certInfo.getNotBefore() != null && certInfo.getNotAfter() != null) {
            TreeItem<String> validityItem = new TreeItem<>("Thời gian hiệu lực");
            addOptionalItem(validityItem, "Từ", DateTimeUtils.toString(certInfo.getNotBefore()));
            addOptionalItem(validityItem, "Đến", DateTimeUtils.toString(certInfo.getNotAfter()));
            parent.getChildren().add(validityItem);
        }
    }

    /** Trả về nhãn phù hợp với loại thuật toán. */
    private static String paramLabel(String algorithm) {
        if (algorithm == null) return "Tham số";
        return switch (algorithm.toUpperCase()) {
            case "RSA" -> "Độ dài khóa";
            case "EC", "ECDSA" -> "Đường cong";
            default -> "Variant";
        };
    }

    private void addSignatureMetadata(TreeItem<String> parent, SignatureInfo sigInfo) {
        if (sigInfo.getSignDate() != null) {
            addOptionalItem(parent, "Thời gian ký", DateTimeUtils.toString(sigInfo.getSignDate()));
        }
        addOptionalItem(parent, "Địa điểm", sigInfo.getLocation());
        addOptionalItem(parent, "Lý do", sigInfo.getReason());
        addOptionalItem(parent, "Thông tin liên hệ", sigInfo.getContactInfo());

        VerificationResult vr = sigInfo.getVerificationResult();

        if (vr.hybridSignature()) {
            // Chữ ký lai: hiển thị cả 2 thuật toán riêng biệt
            TreeItem<String> algItem = new TreeItem<>("Lược đồ ký số lai");
            algItem.setExpanded(true);
            algItem.getChildren().add(new TreeItem<>(
                    "Truyền thống: " + formatSignatureAlgorithm(vr.signatureAlgorithm(), vr.digestAlgorithm())));
            algItem.getChildren().add(new TreeItem<>(
                    "Hậu lượng tử: ML-DSA-44"));
            parent.getChildren().add(algItem);
        } else {
            // Chữ ký thông thường
            addOptionalItem(parent, "Lược đồ ký số",
                    formatSignatureAlgorithm(vr.signatureAlgorithm(), vr.digestAlgorithm()));
        }

        //addOptionalItem(parent, "Thuật toán băm", vr.digestAlgorithm());
    }

    /**
     * Format tên thuật toán ký số dễ đọc cho người dùng.
     * Ví dụ: "SHA256WITHECDSA" → "SHA-256 with ECDSA (secp256r1)"
     */
    private static String formatSignatureAlgorithm(String sigAlg, String digestAlg) {
        if (sigAlg == null) return "";
        // Map tên đầy đủ và sự thân thiện
        return switch (sigAlg.toUpperCase()) {
            case "SHA256WITHECDSA" -> "SHA-256 with ECDSA";
            case "SHA384WITHECDSA" -> "SHA-384 with ECDSA";
            case "SHA512WITHECDSA" -> "SHA-512 with ECDSA";
            case "SHA256WITHRSA"   -> "SHA-256 with RSA";
            case "SHA384WITHRSA"   -> "SHA-384 with RSA";
            case "SHA512WITHRSA"   -> "SHA-512 with RSA";
            case "ML-DSA", "ML-DSA-44" -> "ML-DSA-44 (NIST FIPS 204)";
            case "ML-DSA-65" -> "ML-DSA-65 (NIST FIPS 204)";
            case "ML-DSA-87" -> "ML-DSA-87 (NIST FIPS 204)";
            default -> sigAlg;
        };
    }

    private void addFilterInformation(TreeItem<String> parent, SignatureInfo sigInfo) {
        addOptionalItem(parent, "Filter", sigInfo.getFilter());
        addOptionalItem(parent, "SubFilter", sigInfo.getSubFilter());
    }

    private void addTsaInfo(TreeItem<String> parent, TsaInfo tsaInfo) {
        if (tsaInfo == null)
            return;
        TreeItem<String> tsaItem = new TreeItem<>("Dấu thời gian (TSA)");
        addOptionalItem(tsaItem, "Thời gian", DateTimeUtils.toString(tsaInfo.getGenTime()));
        addOptionalItem(tsaItem, "Số serial", tsaInfo.getSerialNumber());
        addOptionalItem(tsaItem, "Thuật toán băm", tsaInfo.getMessageImprintAlgorithm());
        addOptionalItem(tsaItem, "Policy", tsaInfo.getPolicy());
        CertificateInfo tsaCert = tsaInfo.getTsaCertInfo();
        if (tsaCert != null) {
            TreeItem<String> tsaCertItem = new TreeItem<>("Chứng thư TSA");
            addOptionalItem(tsaCertItem, "Phát hành bởi", tsaCert.getIssuer());
            addOptionalItem(tsaCertItem, "Chủ thể", tsaCert.getSubject());
            if (tsaCert.getNotBefore() != null && tsaCert.getNotAfter() != null) {
                TreeItem<String> validityItem = new TreeItem<>("Thời gian hiệu lực");
                addOptionalItem(validityItem, "Từ", DateTimeUtils.toString(tsaCert.getNotBefore()));
                addOptionalItem(validityItem, "Đến", DateTimeUtils.toString(tsaCert.getNotAfter()));
                tsaCertItem.getChildren().add(validityItem);
            }
            tsaItem.getChildren().add(tsaCertItem);
        }
        parent.getChildren().add(tsaItem);
    }

    public void selectSignature(SignatureInfo sigInfo) {
        if (treeView.getRoot() == null) {
            return;
        }

        treeView.getRoot().setExpanded(true);
        TreeItem<String> item = signatureInfoTreeItemMap.get(sigInfo);
        if (item != null) {
            treeView.getSelectionModel().clearSelection();
            treeView.getSelectionModel().select(item);
            item.setExpanded(true);

            int row = treeView.getRow(item);
            if (row >= 0) {
                treeView.scrollTo(row);
            }
            treeView.requestFocus();
        }
    }

    private void addOptionalItem(TreeItem<String> parent, String label, String value) {
        if (value != null && !value.isBlank()) {
            parent.getChildren().add(new TreeItem<>(label + ": " + value));
        }
    }
}