package com.bank;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/** Creates the main window and loads the first screen. */
public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bank/view/startup.fxml"));
        Scene scene = new Scene(loader.load(), 760, 480);
        scene.getStylesheets().add(getClass().getResource("/com/bank/css/app.css").toExternalForm());

        stage.setTitle("Banking Management System");
        stage.setMinWidth(640);
        stage.setMinHeight(420);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
