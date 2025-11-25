package com.example.aicolorizer.service;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 图像编辑服务
 * 提供绘图、橡皮擦等编辑功能
 */
public class ImageEditService {
    private static final Logger logger = LoggerFactory.getLogger(ImageEditService.class);

    /**
     * 绘制笔刷
     */
    public static void drawBrush(GraphicsContext gc, double x, double y, double brushSize, Color color) {
        gc.setFill(color);
        gc.setStroke(color);
        gc.setLineWidth(brushSize);
        gc.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        gc.setLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        gc.strokeLine(x - brushSize / 2, y, x + brushSize / 2, y);
    }

    /**
     * 绘制圆形笔刷
     */
    public static void drawCircleBrush(GraphicsContext gc, double x, double y, double brushSize, Color color) {
        gc.setFill(color);
        gc.fillOval(x - brushSize / 2, y - brushSize / 2, brushSize, brushSize);
    }

    /**
     * 橡皮擦（清除）
     */
    public static void erase(GraphicsContext gc, double x, double y, double eraserSize) {
        gc.clearRect(x - eraserSize / 2, y - eraserSize / 2, eraserSize, eraserSize);
    }

    /**
     * 从Canvas获取绘制后的图像
     */
    public static Image getCanvasImage(Canvas canvas) {
        WritableImage image = new WritableImage((int) canvas.getWidth(), (int) canvas.getHeight());
        canvas.snapshot(null, image);
        return image;
    }

    /**
     * 调整图像亮度
     */
    public static Image adjustBrightness(Image image, double factor) {
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        WritableImage result = new WritableImage(width, height);

        PixelReader reader = image.getPixelReader();
        PixelWriter writer = result.getPixelWriter();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Color color = reader.getColor(x, y);
                Color adjusted = color.interpolate(Color.WHITE, Math.max(0, Math.min(1, factor - 1)));
                writer.setColor(x, y, adjusted);
            }
        }

        return result;
    }

    /**
     * 调整图像对比度
     */
    public static Image adjustContrast(Image image, double factor) {
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        WritableImage result = new WritableImage(width, height);

        PixelReader reader = image.getPixelReader();
        PixelWriter writer = result.getPixelWriter();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Color color = reader.getColor(x, y);
                double r = Math.min(1, color.getRed() * factor);
                double g = Math.min(1, color.getGreen() * factor);
                double b = Math.min(1, color.getBlue() * factor);
                double a = color.getOpacity();
                writer.setColor(x, y, new Color(r, g, b, a));
            }
        }

        return result;
    }

    /**
     * 调整图像饱和度
     */
    public static Image adjustSaturation(Image image, double factor) {
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        WritableImage result = new WritableImage(width, height);

        PixelReader reader = image.getPixelReader();
        PixelWriter writer = result.getPixelWriter();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Color color = reader.getColor(x, y);
                // Convert RGB to HSB
                double[] hsb = rgbToHsb(color.getRed(), color.getGreen(), color.getBlue());
                hsb[1] = Math.min(1, hsb[1] * factor); // Adjust saturation
                double[] rgb = hsbToRgb(hsb[0], hsb[1], hsb[2]);
                writer.setColor(x, y, new Color(rgb[0], rgb[1], rgb[2], color.getOpacity()));
            }
        }

        return result;
    }

    /**
     * RGB转HSB
     */
    private static double[] rgbToHsb(double r, double g, double b) {
        double max = Math.max(r, Math.max(g, b));
        double min = Math.min(r, Math.min(g, b));
        double delta = max - min;

        double h = 0;
        if (delta != 0) {
            if (max == r) {
                h = ((g - b) / delta + (g < b ? 6 : 0)) / 6;
            } else if (max == g) {
                h = ((b - r) / delta + 2) / 6;
            } else {
                h = ((r - g) / delta + 4) / 6;
            }
        }

        double s = max == 0 ? 0 : delta / max;
        double bri = max;

        return new double[]{h, s, bri};
    }

    /**
     * HSB转RGB
     */
    private static double[] hsbToRgb(double h, double s, double b) {
        double r, g, b_val;

        if (s == 0) {
            r = g = b_val = b;
        } else {
            double hh = h * 6;
            int i = (int) hh;
            double f = hh - i;
            double p = b * (1 - s);
            double q = b * (1 - f * s);
            double t = b * (1 - (1 - f) * s);

            switch (i % 6) {
                case 0: r = b; g = t; b_val = p; break;
                case 1: r = q; g = b; b_val = p; break;
                case 2: r = p; g = b; b_val = t; break;
                case 3: r = p; g = q; b_val = b; break;
                case 4: r = t; g = p; b_val = b; break;
                default: r = b; g = p; b_val = q; break;
            }
        }

        return new double[]{r, g, b_val};
    }

    /**
     * 缩放图像
     */
    public static Image scaleImage(Image image, double width, double height, boolean preserveRatio) {
        return new Image(
            image.getUrl(),
            width,
            height,
            preserveRatio,
            true
        );
    }

    /**
     * 翻转图像（水平）
     */
    public static Image flipHorizontal(Image image) {
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        WritableImage result = new WritableImage(width, height);

        PixelReader reader = image.getPixelReader();
        PixelWriter writer = result.getPixelWriter();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                writer.setColor(width - 1 - x, y, reader.getColor(x, y));
            }
        }

        return result;
    }

    /**
     * 旋转图像
     */
    public static Image rotateImage(Image image, double degrees) {
        // 这是一个简化版，实际应用中可能需要更复杂的旋转算法
        logger.info("Image rotation not fully implemented yet");
        return image;
    }
}
