package com.example.aicolorizer.service;

import javafx.scene.image.Image;
import javafx.embed.swing.SwingFXUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 文件服务
 * 处理图像保存、导出等文件操作
 */
public class FileService {
    private static final Logger logger = LoggerFactory.getLogger(FileService.class);
    private static final String OUTPUT_DIR = "output";
    private static final String BACKUP_DIR = "backup";
    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    /**
     * 保存图像到文件
     */
    public static File saveImage(Image image, String filename) throws IOException {
        Path outputPath = Paths.get(OUTPUT_DIR);
        if (!Files.exists(outputPath)) {
            Files.createDirectories(outputPath);
        }

        File outputFile = new File(outputPath.toFile(), filename);
        BufferedImage bufferedImage = SwingFXUtils.fromFXImage(image, null);
        ImageIO.write(bufferedImage, getFormat(filename), outputFile);

        logger.info("Image saved: " + outputFile.getAbsolutePath());
        return outputFile;
    }

    /**
     * 导出图像（自动生成文件名）
     */
    public static File exportColorizedImage(Image image) throws IOException {
        String timestamp = LocalDateTime.now().format(formatter);
        String filename = "colorized_" + timestamp + ".png";
        return saveImage(image, filename);
    }

    /**
     * 备份图像
     */
    public static File backupImage(Image image) throws IOException {
        Path backupPath = Paths.get(BACKUP_DIR);
        if (!Files.exists(backupPath)) {
            Files.createDirectories(backupPath);
        }

        String timestamp = LocalDateTime.now().format(formatter);
        String filename = "backup_" + timestamp + ".png";
        File backupFile = new File(backupPath.toFile(), filename);
        BufferedImage bufferedImage = SwingFXUtils.fromFXImage(image, null);
        ImageIO.write(bufferedImage, "png", backupFile);

        logger.info("Image backed up: " + backupFile.getAbsolutePath());
        return backupFile;
    }

    /**
     * 从文件加载图像
     */
    public static Image loadImage(File file) throws IOException {
        if (!file.exists()) {
            throw new IOException("File not found: " + file.getAbsolutePath());
        }
        return new Image(file.toURI().toString());
    }

    /**
     * 删除文件
     */
    public static void deleteFile(File file) throws IOException {
        if (file.exists()) {
            Files.delete(file.toPath());
            logger.info("File deleted: " + file.getAbsolutePath());
        }
    }

    /**
     * 获取输出目录
     */
    public static File getOutputDirectory() throws IOException {
        Path outputPath = Paths.get(OUTPUT_DIR);
        if (!Files.exists(outputPath)) {
            Files.createDirectories(outputPath);
        }
        return outputPath.toFile();
    }

    /**
     * 获取文件格式
     */
    private static String getFormat(String filename) {
        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        switch (extension) {
            case "jpg":
            case "jpeg":
                return "jpg";
            case "gif":
                return "gif";
            case "bmp":
                return "bmp";
            default:
                return "png";
        }
    }

    /**
     * 清理输出目录（可选）
     */
    public static void cleanOutputDirectory() {
        try {
            Path outputPath = Paths.get(OUTPUT_DIR);
            if (Files.exists(outputPath)) {
                Files.walk(outputPath)
                    .filter(Files::isRegularFile)
                    .forEach(file -> {
                        try {
                            Files.delete(file);
                        } catch (IOException e) {
                            logger.warn("Failed to delete file: " + file);
                        }
                    });
            }
        } catch (IOException e) {
            logger.error("Failed to clean output directory", e);
        }
    }
}
