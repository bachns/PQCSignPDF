package org.vgca.qsignpdf.ui.dialog;

import javafx.scene.control.Alert;
import javafx.stage.Window;

import org.vgca.qsignpdf.util.Constants;

public class MessageDialog {
    private MessageDialog() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static void showInfo(Window owner, String headerText, String contentText) {
        show(owner, Alert.AlertType.INFORMATION, Constants.UserInterface.TITLE_INFO, headerText, contentText);
    }

    public static void showError(Window owner, String headerText, String contentText) {
        show(owner, Alert.AlertType.ERROR, Constants.UserInterface.TITLE_ERROR, headerText, contentText);
    }

    public static void showWarning(Window owner, String headerText, String contentText) {
        show(owner, Alert.AlertType.WARNING, Constants.UserInterface.TITLE_WARNING, headerText, contentText);
    }

    private static void show(Window owner, Alert.AlertType alertType, String title, String headerText,
            String contentText) {
        Alert alert = createAlert(owner, alertType, title, headerText, contentText);
        alert.showAndWait();
    }

    public static Alert createAlertConfirmation(Window owner, String headerText, String contentText) {
        return createAlert(owner, Alert.AlertType.CONFIRMATION, Constants.UserInterface.TITLE_CONFIRMATION, headerText,
                contentText);
    }

    private static Alert createAlert(Window owner, Alert.AlertType alertType, String title, String headerText,
            String contentText) {
        Alert alert = new Alert(alertType);
        alert.setTitle(title);
        alert.setHeaderText(headerText);
        alert.setContentText(contentText);
        alert.initOwner(owner);
        return alert;
    }

}