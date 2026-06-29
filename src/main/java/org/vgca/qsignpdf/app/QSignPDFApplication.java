package org.vgca.qsignpdf.app;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import org.vgca.qsignpdf.controller.MainController;

import java.io.IOException;

public class QSignPDFApplication extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(getClass().getResource("/ui/fxml/q-sign-pdf.fxml"));
        Parent root = fxmlLoader.load();
        MainController controller = fxmlLoader.getController();
        controller.setHostServices(getHostServices());
        Scene scene = new Scene(root, 860, 640);
        stage.setTitle("qSignPDF");
        stage.setScene(scene);
        stage.show();
    }
}
