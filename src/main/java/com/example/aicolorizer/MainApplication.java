package com.example.aicolorizer;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class MainApplication extends Application {
    private static final Logger logger = LoggerFactory.getLogger(MainApplication.class);

    @Override
    public void start(Stage stage) throws IOException {
        logger.info("Starting AI Colorizer Application");

        // 使用新的简化版本
        String fxmlFile = "colorizer-view-v2.fxml";
        FXMLLoader fxmlLoader = new FXMLLoader(MainApplication.class.getResource(fxmlFile));
        Scene scene = new Scene(fxmlLoader.load(), 1400, 900);

        stage.setTitle("AI Anime Line Art Colorizer - Professional Edition");
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            logger.info("Application closing");
            System.exit(0);
        });
        stage.show();

        logger.info("Application started successfully");
    }

    public static void main(String[] args) {
        logger.info("Launching application");
        launch();
    }
}
