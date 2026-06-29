package org.vgca.qsignpdf.controller;

import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.MenuItem;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Window;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.materialdesign2.MaterialDesignC;
import org.kordamp.ikonli.materialdesign2.MaterialDesignE;
import org.kordamp.ikonli.materialdesign2.MaterialDesignF;
import org.kordamp.ikonli.materialdesign2.MaterialDesignI;
import org.vgca.qsignpdf.config.AppConfig;
import org.vgca.qsignpdf.config.ConfigService;
import org.vgca.qsignpdf.ui.dialog.AboutDialog;
import org.vgca.qsignpdf.ui.dialog.ConfigDialog;
import org.vgca.qsignpdf.ui.dialog.MessageDialog;
import org.vgca.qsignpdf.ui.viewer.PDFView;

import java.io.File;
import java.net.URL;
import java.util.Optional;
import java.util.ResourceBundle;

@Slf4j
public class MainController implements Initializable {

    private static final String HOME_PAGE = "https://dichvucong.ca.gov.vn/";
    private static final String DEFAULT_PDF = "/statics/sample.pdf";
    private final PDFView pdfView = new PDFView();
    @Setter
    private HostServices hostServices;
    @FXML
    private VBox vBox;
    @FXML
    private MenuItem openMenuItem;
    @FXML
    private MenuItem closeMenuItem;
    @FXML
    private MenuItem quitMenuItem;
    @FXML
    private CheckMenuItem panelMenuItem;
    @FXML
    private MenuItem configMenuItem;
    @FXML
    private MenuItem aboutMenuItem;
    @FXML
    private MenuItem homeMenuItem;

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        initializeLayout();
        setupMenus();
        loadDefaultDocument();
    }

    private void initializeLayout() {
        VBox.setVgrow(pdfView, Priority.ALWAYS);
        vBox.getChildren().add(pdfView);
    }

    private void setupMenus() {
        // File Menu
        configureMenuItem(openMenuItem, MaterialDesignF.FILE_OUTLINE, "Ctrl+O", this::onOpenFile);
        configureMenuItem(closeMenuItem, MaterialDesignC.CLOSE_CIRCLE_OUTLINE, "Ctrl+W", this::onCloseFile);
        configureMenuItem(quitMenuItem, MaterialDesignE.EXIT_TO_APP, "Ctrl+Q", e -> Platform.exit());

        // View Menu
        panelMenuItem.selectedProperty().bindBidirectional(pdfView.showSignaturePanelProperty());
        panelMenuItem.setAccelerator(KeyCombination.valueOf("Ctrl+P"));
        configMenuItem.setOnAction(e -> onConfigureSettings());

        // Help Menu
        configureMenuItem(aboutMenuItem, MaterialDesignI.INFORMATION_OUTLINE, null, e -> AboutDialog.show(getWindow()));
        homeMenuItem.setOnAction(e -> openHomePage());
    }

    private void loadDefaultDocument() {
        try {
            java.io.InputStream resourceStream = getClass().getResourceAsStream(DEFAULT_PDF);
            if (resourceStream == null) {
                log.warn("Default PDF resource not found: {}", DEFAULT_PDF);
                return;
            }

            String userHome = System.getProperty("user.home");
            File defaultFile = new File(userHome, "sample.pdf");

            // Luôn copy bản mới từ classpath để đảm bảo file luôn sạch,
            // không bị ảnh hưởng bởi các chữ ký cũ từ lần ký trước.
            try (java.io.OutputStream out = new java.io.FileOutputStream(defaultFile)) {
                resourceStream.transferTo(out);
            }
            log.info("Loaded default PDF to: {}", defaultFile.getAbsolutePath());

            pdfView.load(defaultFile);
        } catch (Exception e) {
            log.error("Failed to load default document", e);
        }
    }

    private void onOpenFile(ActionEvent event) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn file PDF");
        fileChooser.getExtensionFilters().addAll(
                new ExtensionFilter("PDF Files", "*.pdf"),
                new ExtensionFilter("All Files", "*.*"));

        File selectedFile = fileChooser.showOpenDialog(getWindow());
        if (selectedFile != null) {
            try {
                pdfView.load(selectedFile);
            } catch (Exception e) {
                log.error("Failed to load PDF", e);
                MessageDialog.showError(getWindow(), "Lỗi đọc file PDF", e.getMessage());
            }
        }
    }

    private void onCloseFile(ActionEvent event) {
        pdfView.unload();
    }

    private void onConfigureSettings() {
        AppConfig currentConfig = ConfigService.getInstance().getAppConfig();

        ConfigDialog dialog = new ConfigDialog(getWindow(), currentConfig);
        Optional<AppConfig> result = dialog.showAndWait();

        result.ifPresent(newConfig -> {
            ConfigService.getInstance().updateConfig(newConfig);
            log.info("Configuration updated via GUI");
        });
    }

    private void openHomePage() {
        if (hostServices != null) {
            hostServices.showDocument(HOME_PAGE);
        }
    }

    private void configureMenuItem(MenuItem item, Ikon icon, String accelerator,
            javafx.event.EventHandler<ActionEvent> handler) {
        item.setGraphic(new FontIcon(icon));
        if (accelerator != null) {
            item.setAccelerator(KeyCombination.valueOf(accelerator));
        }
        item.setOnAction(handler);
    }

    private Window getWindow() {
        return vBox.getScene().getWindow();
    }

}