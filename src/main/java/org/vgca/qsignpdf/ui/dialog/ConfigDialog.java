package org.vgca.qsignpdf.ui.dialog;

import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.materialdesign2.MaterialDesignF;
import org.vgca.qsignpdf.config.AppConfig;
import org.vgca.qsignpdf.model.SigningMode;

import java.io.File;

public class ConfigDialog extends Dialog<AppConfig> {

    private final TextField imageField = new TextField();
    private final TextField p12PathField = new TextField();
    private final PasswordField p12PassField = new PasswordField();
    private final TextField trustStorePathField = new TextField();
    private final PasswordField trustStorePassField = new PasswordField();
    private final TextField intermediateStorePathField = new TextField();
    private final PasswordField intermediateStorePassField = new PasswordField();

    private CheckBox chkTsaEnabled;
    private TextField tsaUrlField;
    private CheckBox chkVerifyTsa;
    private CheckBox chkOcspEnabled;
    private CheckBox chkCrlEnabled;

    // Signing mode controls
    private ToggleGroup signingModeGroup;
    private RadioButton rbPqcOnly;
    private RadioButton rbTradOnly;
    private RadioButton rbHybrid;
    private TextField pqcAliasField;
    private TextField tradAliasField;

    public ConfigDialog(Window owner, AppConfig currentConfig) {
        setTitle("Cấu hình chữ ký số");
        setHeaderText("Cấu hình chữ ký số và chứng thư số gốc tin cậy");
        initOwner(owner);

        buildUI();
        loadValues(currentConfig);
        setupResultConverter();
    }

    private void buildUI() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);

        int row = 0;

        // ── Section 1: Hình ảnh & P12 ──────────────────────────
        grid.add(new Label("Hình ảnh chữ ký:"), 0, row);
        imageField.setPromptText("Chọn tệp tin hình ảnh");
        grid.add(imageField, 1, row);
        grid.add(createBrowseButton(imageField, "*.png"), 2, row++);

        grid.add(new Label("Tệp tin keystore (p12):"), 0, row);
        p12PathField.setPromptText("Chọn tệp tin keystore");
        p12PathField.setPrefWidth(300);
        grid.add(p12PathField, 1, row);
        grid.add(createBrowseButton(p12PathField, "*.p12"), 2, row++);

        grid.add(new Label("Mật khẩu của keystore:"), 0, row);
        grid.add(p12PassField, 1, row++);

        // ── Section 2: Chế độ ký số ────────────────────────────
        grid.add(new Separator(), 0, row++, 3, 1);

        Label lblSignMode = new Label("Chế độ ký số:");
        lblSignMode.setStyle("-fx-font-weight: bold;");
        grid.add(lblSignMode, 0, row++, 3, 1);

        signingModeGroup = new ToggleGroup();

        rbPqcOnly = new RadioButton(SigningMode.PQC_ONLY.getDisplayName());
        rbPqcOnly.setToggleGroup(signingModeGroup);
        rbPqcOnly.setUserData(SigningMode.PQC_ONLY);
        grid.add(rbPqcOnly, 0, row++, 3, 1);

        rbTradOnly = new RadioButton(SigningMode.TRADITIONAL_ONLY.getDisplayName());
        rbTradOnly.setToggleGroup(signingModeGroup);
        rbTradOnly.setUserData(SigningMode.TRADITIONAL_ONLY);
        grid.add(rbTradOnly, 0, row++, 3, 1);

        rbHybrid = new RadioButton(SigningMode.HYBRID.getDisplayName());
        rbHybrid.setToggleGroup(signingModeGroup);
        rbHybrid.setUserData(SigningMode.HYBRID);
        grid.add(rbHybrid, 0, row++, 3, 1);

        // ── Alias PQC & Traditional ─────────────────────────────
        grid.add(new Label("Alias khóa PQC:"), 0, row);
        pqcAliasField = new TextField();
        pqcAliasField.setPromptText("ml-dsa");
        grid.add(pqcAliasField, 1, row++, 2, 1);

        grid.add(new Label("Alias khóa truyền thống:"), 0, row);
        tradAliasField = new TextField();
        tradAliasField.setPromptText("ecc");
        grid.add(tradAliasField, 1, row++, 2, 1);

        // Ẩn/hiện alias fields theo chế độ
        signingModeGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null) return;
            SigningMode mode = (SigningMode) newToggle.getUserData();
            pqcAliasField.setDisable(mode == SigningMode.TRADITIONAL_ONLY);
            tradAliasField.setDisable(mode == SigningMode.PQC_ONLY);
        });

        // ── Section 3: TrustStore ───────────────────────────────
        grid.add(new Separator(), 0, row++, 3, 1);

        grid.add(new Label("Tệp tin truststore:"), 0, row);
        trustStorePathField.setPromptText("Chọn tệp tin truststore");
        grid.add(trustStorePathField, 1, row);
        grid.add(createBrowseButton(trustStorePathField, "*.*"), 2, row++);

        grid.add(new Label("Mật khẩu của truststore:"), 0, row);
        grid.add(trustStorePassField, 1, row++);

        // ── Section 4: Intermediate Store ──────────────────────
        grid.add(new Separator(), 0, row++, 3, 1);

        grid.add(new Label("Tệp tin intermediate store:"), 0, row);
        intermediateStorePathField.setPromptText("Chọn tệp tin intermediate store");
        grid.add(intermediateStorePathField, 1, row);
        grid.add(createBrowseButton(intermediateStorePathField, "*.*"), 2, row++);

        grid.add(new Label("Mật khẩu của intermediate store:"), 0, row);
        grid.add(intermediateStorePassField, 1, row++);

        // ── Section 5: TSA ──────────────────────────────────────
        grid.add(new Separator(), 0, row++, 3, 1);

        chkTsaEnabled = new CheckBox("Ký số có gắn tham chiếu thời gian (TSA)");
        grid.add(chkTsaEnabled, 0, row++, 3, 1);

        grid.add(new Label("Địa chỉ máy chủ TSA:"), 0, row);
        tsaUrlField = new TextField();
        tsaUrlField.setPromptText("http://tsa.ca.gov.vn");
        tsaUrlField.disableProperty().bind(chkTsaEnabled.selectedProperty().not());
        grid.add(tsaUrlField, 1, row++, 2, 1);

        chkVerifyTsa = new CheckBox("Xác thực cả TSA");
        chkVerifyTsa.setTooltip(new Tooltip("Kiểm tra tính hợp lệ của dấu thời gian khi xác thực chữ ký"));
        grid.add(chkVerifyTsa, 0, row++, 3, 1);

        // ── Section 6: Revocation ───────────────────────────────
        grid.add(new Separator(), 0, row++, 3, 1);

        chkOcspEnabled = new CheckBox("Kiểm tra OCSP");
        grid.add(chkOcspEnabled, 0, row++, 3, 1);

        chkCrlEnabled = new CheckBox("Kiểm tra CRL");
        grid.add(chkCrlEnabled, 0, row++, 3, 1);

        getDialogPane().setContent(grid);
        getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
    }

    private Button createBrowseButton(TextField targetField, String extension) {
        Button btn = new Button("", new FontIcon(MaterialDesignF.FOLDER_OPEN));
        btn.setOnAction(e -> chooseFile(targetField, extension));
        return btn;
    }

    private void loadValues(AppConfig config) {
        if (config == null) return;

        imageField.setText(config.getImagePath());
        p12PathField.setText(config.getKeyStorePath());
        p12PassField.setText(config.getKeyStorePassword());
        trustStorePathField.setText(config.getTrustStorePath());
        trustStorePassField.setText(config.getTrustStorePassword());
        intermediateStorePathField.setText(config.getIntermediateCertStorePath());
        intermediateStorePassField.setText(config.getIntermediateCertStorePassword());

        // Signing mode
        SigningMode mode = config.getSigningMode() != null ? config.getSigningMode() : SigningMode.PQC_ONLY;
        for (Toggle toggle : signingModeGroup.getToggles()) {
            if (toggle.getUserData() == mode) {
                signingModeGroup.selectToggle(toggle);
                break;
            }
        }

        pqcAliasField.setText(config.getPqcAlias() != null ? config.getPqcAlias() : "ml-dsa");
        tradAliasField.setText(config.getTraditionalAlias() != null ? config.getTraditionalAlias() : "ecc");

        // TSA & Revocation
        chkTsaEnabled.setSelected(config.isTsaEnabled());
        tsaUrlField.setText(config.getTsaUrl());
        chkVerifyTsa.setSelected(config.isVerifyTsa());
        chkOcspEnabled.setSelected(config.isOcspEnabled());
        chkCrlEnabled.setSelected(config.isCrlEnabled());
    }

    private void setupResultConverter() {
        setResultConverter(dialogButton -> {
            if (dialogButton == ButtonType.OK) {
                AppConfig newConfig = new AppConfig();
                newConfig.setKeyStorePath(p12PathField.getText());
                newConfig.setKeyStorePassword(p12PassField.getText());
                newConfig.setTrustStorePath(trustStorePathField.getText());
                newConfig.setTrustStorePassword(trustStorePassField.getText());
                newConfig.setIntermediateCertStorePath(intermediateStorePathField.getText());
                newConfig.setIntermediateCertStorePassword(intermediateStorePassField.getText());
                newConfig.setImagePath(imageField.getText());

                // Signing mode
                Toggle selected = signingModeGroup.getSelectedToggle();
                if (selected != null) {
                    newConfig.setSigningMode((SigningMode) selected.getUserData());
                } else {
                    newConfig.setSigningMode(SigningMode.PQC_ONLY);
                }
                newConfig.setPqcAlias(pqcAliasField.getText().isBlank() ? "ml-dsa" : pqcAliasField.getText().trim());
                newConfig.setTraditionalAlias(tradAliasField.getText().isBlank() ? "ecc" : tradAliasField.getText().trim());

                // TSA & Revocation
                newConfig.setTsaEnabled(chkTsaEnabled.isSelected());
                newConfig.setTsaUrl(tsaUrlField.getText());
                newConfig.setVerifyTsa(chkVerifyTsa.isSelected());
                newConfig.setOcspEnabled(chkOcspEnabled.isSelected());
                newConfig.setCrlEnabled(chkCrlEnabled.isSelected());
                return newConfig;
            }
            return null;
        });
    }

    private void chooseFile(TextField targetField, String extension) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select File");
        if (!"*.*".equals(extension)) {
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Key Files", extension));
        }
        File file = fileChooser.showOpenDialog(getOwner());
        if (file != null) {
            targetField.setText(file.getAbsolutePath());
        }
    }
}