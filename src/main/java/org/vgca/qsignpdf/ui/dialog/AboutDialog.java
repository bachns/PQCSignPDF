package org.vgca.qsignpdf.ui.dialog;

import java.io.InputStream;

import org.vgca.qsignpdf.util.Constants;

import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Window;

public class AboutDialog {

    private static final String LOGO_PATH = "/statics/vgca-logo.png";
    private static final double LOGO_HEIGHT = 48.0;

    private static final String ABOUT_TEXT = """
            Đây là phần mềm hỗ trợ ký số PDF sử dụng thuật toán mã hóa post-quantum.

            Vui lòng lưu ý, đây là phiên bản thử nghiệm chỉ mục đích nghiên cứu, không sử dụng phần mềm trong môi trường sản xuất.

            Phiên bản: 1.1.0.2-beta
            Phát triển bởi: Bách Nguyễn
            Email: bachns@ca.gov.vn
            """;

    private AboutDialog() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static void show(Window owner) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(Constants.UserInterface.TITLE_INFO);
        alert.setHeaderText("qSignPDF - Phần mềm ký số hậu lượng tử");
        alert.setContentText(ABOUT_TEXT);
        alert.initOwner(owner);

        ImageView logo = createLogoImageView();
        if (logo != null) {
            alert.getDialogPane().setGraphic(logo);
        }

        alert.showAndWait();
    }

    private static ImageView createLogoImageView() {
        try (InputStream stream = AboutDialog.class.getResourceAsStream(LOGO_PATH)) {
            if (stream == null)
                return null;

            Image image = new Image(stream);
            ImageView imageView = new ImageView(image);
            imageView.setFitHeight(LOGO_HEIGHT);
            imageView.setPreserveRatio(true);
            return imageView;
        } catch (Exception e) {
            return null;
        }
    }
}