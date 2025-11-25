package com.example.aicolorizer;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * 独立的专业级绘图应用程序
 * 这是完整的数字绘图编辑器，可以完成所有绘画工作
 * 完成后可以导出线稿到着色模块进行AI着色
 *
 * 启动方式：
 * mvn clean javafx:run -Djavafx.main.class=com.example.aicolorizer.DrawingApplication
 *
 * 或者直接运行：
 * java -cp ... com.example.aicolorizer.DrawingApplication
 */
public class DrawingApplication extends Application {
    private static final Logger logger = LoggerFactory.getLogger(DrawingApplication.class);

    @Override
    public void start(Stage stage) throws IOException {
        logger.info("启动专业级绘图应用");

        FXMLLoader fxmlLoader = new FXMLLoader(DrawingApplication.class.getResource("drawing-app.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 1600, 1000);

        stage.setTitle("AI Colorizer - 专业级绘图编辑器");
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            logger.info("绘图应用关闭");
            System.exit(0);
        });
        stage.show();

        logger.info("绘图应用启动成功");
    }

    public static void main(String[] args) {
        logger.info("启动绘图应用程序");
        launch();
    }
}
