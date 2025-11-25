package com.example.aicolorizer;

import com.example.aicolorizer.service.ReplicateService;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

public class DrawingAppController {
    private static final Logger logger = LoggerFactory.getLogger(DrawingAppController.class);

    @FXML private Canvas drawingCanvas;
    @FXML private ComboBox<String> brushComboBox;
    @FXML private ColorPicker colorPicker;
    @FXML private Label colorHexLabel;
    @FXML private Slider sizeSlider;
    @FXML private Label sizeLabel;
    @FXML private Slider hardnessSlider;
    @FXML private Label hardnessLabel;
    @FXML private Slider opacitySlider;
    @FXML private Label opacityLabel;
    @FXML private ListView<String> layerListView;
    @FXML private TextArea logArea;
    @FXML private Label statusLabel;
    @FXML private Label zoomLabel;
    @FXML private Label coordLabel;
    @FXML private Label canvasInfoLabel;
    @FXML private ProgressBar progressBar;

    private GraphicsContext gc;
    private boolean isDrawing = false;
    private double lastX, lastY;
    private double zoomLevel = 1.0;
    private double panOffsetX = 0;
    private double panOffsetY = 0;
    private WritableImage canvasBuffer;
    private List<String> layers = new ArrayList<>();
    private String currentLayer = "图层 1";
    private Stack<WritableImage> undoStack = new Stack<>();
    private Stack<WritableImage> redoStack = new Stack<>();
    private final int CANVAS_WIDTH = 2048;
    private final int CANVAS_HEIGHT = 1536;
    private ReplicateService replicateService;
    private boolean isColorizing = false;

    @FXML
    public void initialize() {
        logger.info("初始化绘图应用");

        gc = drawingCanvas.getGraphicsContext2D();

        // 创建高分辨率缓冲区
        canvasBuffer = new WritableImage(CANVAS_WIDTH, CANVAS_HEIGHT);

        // 填充白色背景
        fillBuffer(Color.WHITE);
        redraw();

        // 初始化着色服务
        replicateService = new ReplicateService();

        // 初始化笔刷列表
        initializeBrushes();

        // 初始化颜色选择器
        colorPicker.setValue(Color.BLACK);
        updateColorLabel();
        colorPicker.setOnAction(e -> updateColorLabel());

        // 初始化笔刷参数滑块
        sizeSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            sizeLabel.setText(String.format("%.0f", newVal));
        });

        hardnessSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            hardnessLabel.setText(String.format("%.0f", newVal));
        });

        opacitySlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            opacityLabel.setText(String.format("%.0f", newVal));
        });

        // 初始化图层列表
        initializeLayers();

        // 设置画布事件处理
        drawingCanvas.setOnMousePressed(this::onCanvasMousePressed);
        drawingCanvas.setOnMouseDragged(this::onCanvasMouseDragged);
        drawingCanvas.setOnMouseReleased(this::onCanvasMouseReleased);
        drawingCanvas.setOnMouseMoved(this::onCanvasMouseMoved);
        drawingCanvas.setOnScroll(this::onCanvasScroll);

        // 初始化进度条
        progressBar.setVisible(false);

        // 保存初始状态到撤销栈
        saveState();

        log("✅ 绘图应用已启动，画布: " + CANVAS_WIDTH + "×" + CANVAS_HEIGHT);
        updateStatus("就绪");
    }

    private void initializeBrushes() {
        String[] brushes = {
            "圆形笔",
            "铅笔",
            "钢笔",
            "水彩笔",
            "油画笔",
            "干笔",
            "喷枪",
            "粉笔",
            "马克笔",
            "毛笔",
            "柔笔",
            "纹理笔",
            "融合笔",
            "橡皮"
        };
        brushComboBox.getItems().addAll(brushes);
        brushComboBox.setValue(brushes[0]);
    }

    private void initializeLayers() {
        layers.add(currentLayer);
        layerListView.getItems().add(currentLayer);
        layerListView.getSelectionModel().select(0);
    }

    private void updateColorLabel() {
        Color color = colorPicker.getValue();
        String hex = String.format("#%02X%02X%02X",
                (int)(color.getRed() * 255),
                (int)(color.getGreen() * 255),
                (int)(color.getBlue() * 255));
        colorHexLabel.setText(hex);
    }

    private void onCanvasMousePressed(MouseEvent e) {
        isDrawing = true;
        lastX = screenToCanvasX(e.getX());
        lastY = screenToCanvasY(e.getY());
        updateStatus("绘画中...");
    }

    private void onCanvasMouseDragged(MouseEvent e) {
        if (!isDrawing) return;

        double currentX = screenToCanvasX(e.getX());
        double currentY = screenToCanvasY(e.getY());

        Color color = colorPicker.getValue();
        double size = sizeSlider.getValue();
        double opacity = opacitySlider.getValue() / 100.0;

        drawStroke(lastX, lastY, currentX, currentY, color, size, opacity);

        lastX = currentX;
        lastY = currentY;
        redraw();
    }

    private void onCanvasMouseReleased(MouseEvent e) {
        isDrawing = false;
        updateStatus("就绪");
        saveState();
        log("✓ 完成笔画");
    }

    private void onCanvasMouseMoved(MouseEvent e) {
        double canvasX = screenToCanvasX(e.getX());
        double canvasY = screenToCanvasY(e.getY());
        coordLabel.setText(String.format("X: %.0f Y: %.0f", canvasX, canvasY));
    }

    private void onCanvasScroll(javafx.scene.input.ScrollEvent e) {
        double delta = e.getDeltaY();
        double oldZoom = zoomLevel;

        if (delta > 0) {
            zoomLevel = Math.min(3.0, zoomLevel * 1.1);
        } else {
            zoomLevel = Math.max(0.25, zoomLevel / 1.1);
        }

        updateZoomDisplay();
        redraw();
        e.consume();
    }

    private double screenToCanvasX(double screenX) {
        return (screenX - panOffsetX) / zoomLevel;
    }

    private double screenToCanvasY(double screenY) {
        return (screenY - panOffsetY) / zoomLevel;
    }

    private void drawStroke(double fromX, double fromY, double toX, double toY,
                           Color color, double size, double opacity) {
        String brush = brushComboBox.getValue();

        if (fromX < 0 || fromY < 0 || fromX >= CANVAS_WIDTH || fromY >= CANVAS_HEIGHT) return;
        if (toX < 0 || toY < 0 || toX >= CANVAS_WIDTH || toY >= CANVAS_HEIGHT) return;

        if ("橡皮".equals(brush)) {
            clearBuffer((int)toX, (int)toY, (int)size);
        } else {
            drawLineOnBuffer((int)fromX, (int)fromY, (int)toX, (int)toY, color, size, opacity);
        }
    }

    private void drawLineOnBuffer(int x1, int y1, int x2, int y2, Color color, double size, double opacity) {
        int radius = (int)(size / 2);

        // Bresenham's line algorithm
        int dx = Math.abs(x2 - x1);
        int dy = Math.abs(y2 - y1);
        int sx = x1 < x2 ? 1 : -1;
        int sy = y1 < y2 ? 1 : -1;
        int err = dx - dy;

        int x = x1;
        int y = y1;

        while (true) {
            drawCircleOnBuffer(x, y, radius, color, opacity);

            if (x == x2 && y == y2) break;
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                y += sy;
            }
        }
    }

    private void drawCircleOnBuffer(int cx, int cy, int radius, Color color, double opacity) {
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (x*x + y*y <= radius*radius) {
                    int px = cx + x;
                    int py = cy + y;
                    if (px >= 0 && px < CANVAS_WIDTH && py >= 0 && py < CANVAS_HEIGHT) {
                        setPixelWithOpacity(px, py, color, opacity);
                    }
                }
            }
        }
    }

    private void setPixelWithOpacity(int x, int y, Color color, double opacity) {
        int argb = canvasBuffer.getPixelReader().getArgb(x, y);
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;

        int newR = (int)(r * (1 - opacity) + color.getRed() * 255 * opacity);
        int newG = (int)(g * (1 - opacity) + color.getGreen() * 255 * opacity);
        int newB = (int)(b * (1 - opacity) + color.getBlue() * 255 * opacity);

        int newArgb = (a << 24) | (newR << 16) | (newG << 8) | newB;
        canvasBuffer.getPixelWriter().setArgb(x, y, newArgb);
    }

    private void clearBuffer(int cx, int cy, int radius) {
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (x*x + y*y <= radius*radius) {
                    int px = cx + x;
                    int py = cy + y;
                    if (px >= 0 && px < CANVAS_WIDTH && py >= 0 && py < CANVAS_HEIGHT) {
                        canvasBuffer.getPixelWriter().setArgb(px, py, 0xFFFFFFFF);
                    }
                }
            }
        }
    }

    private void fillBuffer(Color color) {
        int argb = (int)(color.getRed() * 255) << 16 | (int)(color.getGreen() * 255) << 8 | (int)(color.getBlue() * 255) | 0xFF000000;
        for (int y = 0; y < CANVAS_HEIGHT; y++) {
            for (int x = 0; x < CANVAS_WIDTH; x++) {
                canvasBuffer.getPixelWriter().setArgb(x, y, argb);
            }
        }
    }

    private void redraw() {
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, drawingCanvas.getWidth(), drawingCanvas.getHeight());

        // 计算显示尺寸
        double displayWidth = CANVAS_WIDTH * zoomLevel;
        double displayHeight = CANVAS_HEIGHT * zoomLevel;

        // 自动居中
        if (panOffsetX == 0 && panOffsetY == 0) {
            panOffsetX = (drawingCanvas.getWidth() - displayWidth) / 2;
            panOffsetY = (drawingCanvas.getHeight() - displayHeight) / 2;
        }

        // 绘制缓冲区
        gc.drawImage(canvasBuffer, panOffsetX, panOffsetY, displayWidth, displayHeight);

        // 绘制网格（可选）
        drawGrid();
    }

    private void drawGrid() {
        gc.setStroke(Color.color(0.9, 0.9, 0.9, 0.3));
        gc.setLineWidth(0.5);

        double cellSize = 50 * zoomLevel;
        if (cellSize < 10) return;

        for (double x = panOffsetX; x < drawingCanvas.getWidth(); x += cellSize) {
            gc.strokeLine(x, 0, x, drawingCanvas.getHeight());
        }
        for (double y = panOffsetY; y < drawingCanvas.getHeight(); y += cellSize) {
            gc.strokeLine(0, y, drawingCanvas.getWidth(), y);
        }
    }

    @FXML
    private void onNewClick() {
        log("📁 新建画布");
        fillBuffer(Color.WHITE);
        zoomLevel = 1.0;
        panOffsetX = 0;
        panOffsetY = 0;
        redraw();
        saveState();
        updateStatus("新建画布");
    }

    @FXML
    private void onOpenClick() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("打开图片");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("图片文件", "*.png", "*.jpg", "*.jpeg", "*.bmp"),
                new FileChooser.ExtensionFilter("所有文件", "*.*")
        );

        File file = fileChooser.showOpenDialog(drawingCanvas.getScene().getWindow());
        if (file != null) {
            try {
                Image image = new Image(file.toURI().toString());
                pasteImageToBuffer(image);
                zoomLevel = 1.0;
                panOffsetX = 0;
                panOffsetY = 0;
                redraw();
                saveState();
                log("📂 成功打开: " + file.getName() + " (" + (int)image.getWidth() + "×" + (int)image.getHeight() + ")");
                updateStatus("已打开图片");
            } catch (Exception e) {
                log("❌ 打开图片失败: " + e.getMessage());
                logger.error("Failed to open image", e);
            }
        }
    }

    private void pasteImageToBuffer(Image image) {
        double imgWidth = image.getWidth();
        double imgHeight = image.getHeight();

        // 计算缩放后的尺寸，保持纵横比
        double scale = Math.min(CANVAS_WIDTH / imgWidth, CANVAS_HEIGHT / imgHeight);
        int newWidth = (int)(imgWidth * scale);
        int newHeight = (int)(imgHeight * scale);

        // 计算居中位置
        int offsetX = (CANVAS_WIDTH - newWidth) / 2;
        int offsetY = (CANVAS_HEIGHT - newHeight) / 2;

        // 清空画布
        fillBuffer(Color.WHITE);

        // 绘制缩放后的图片
        for (int y = 0; y < newHeight; y++) {
            for (int x = 0; x < newWidth; x++) {
                int srcX = (int)(x / scale);
                int srcY = (int)(y / scale);
                int srcPixel = image.getPixelReader().getArgb(srcX, srcY);
                canvasBuffer.getPixelWriter().setArgb(offsetX + x, offsetY + y, srcPixel);
            }
        }
    }

    @FXML
    private void onSaveClick() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("保存画布");
        fileChooser.setInitialFileName("drawing_" + System.currentTimeMillis() + ".png");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("PNG 图片", "*.png")
        );

        File file = fileChooser.showSaveDialog(drawingCanvas.getScene().getWindow());
        if (file != null) {
            try {
                saveCanvasToFile(file);
                log("💾 已保存: " + file.getAbsolutePath());
                updateStatus("画布已保存");
            } catch (IOException e) {
                log("❌ 保存失败: " + e.getMessage());
                logger.error("Failed to save canvas", e);
            }
        }
    }

    @FXML
    private void onUndoClick() {
        if (!undoStack.isEmpty()) {
            redoStack.push(undoStack.pop());
            if (!undoStack.isEmpty()) {
                WritableImage image = undoStack.peek();
                gc.drawImage(image, 0, 0);
            } else {
                gc.setFill(Color.WHITE);
                gc.fillRect(0, 0, drawingCanvas.getWidth(), drawingCanvas.getHeight());
            }
            log("↶ 撤销");
            updateStatus("已撤销");
        }
    }

    @FXML
    private void onRedoClick() {
        if (!redoStack.isEmpty()) {
            WritableImage image = redoStack.pop();
            gc.drawImage(image, 0, 0);
            undoStack.push(image);
            log("↷ 重做");
            updateStatus("已重做");
        }
    }

    @FXML
    private void onExportToColoringClick() {
        if (isColorizing) {
            log("⏳ 正在着色中，请稍候...");
            return;
        }

        try {
            // 保存当前画布为临时文件
            String appDir = System.getProperty("user.dir");
            String tempDir = appDir + File.separator + ".temp";
            new File(tempDir).mkdirs();

            String fileName = "temp_sketch_" + System.currentTimeMillis() + ".png";
            String filePath = tempDir + File.separator + fileName;

            saveCanvasToFile(new File(filePath));
            log("✨ 正在AI着色，请耐心等待...");
            updateStatus("AI着色中...");

            isColorizing = true;
            progressBar.setVisible(true);

            // 异步调用着色服务
            replicateService.colorizeImageAsync(
                    new File(filePath),
                    progress -> {
                        Platform.runLater(() -> {
                            log("📊 " + progress);
                        });
                    },
                    colorizedImage -> {
                        Platform.runLater(() -> {
                            // 将着色结果粘贴到画布
                            pasteImageToBuffer(colorizedImage);
                            redraw();
                            saveState();
                            log("✅ 着色完成！");
                            updateStatus("着色完成");
                            isColorizing = false;
                            progressBar.setVisible(false);
                        });
                    },
                    error -> {
                        Platform.runLater(() -> {
                            log("❌ " + error);
                            updateStatus("着色失败");
                            isColorizing = false;
                            progressBar.setVisible(false);
                        });
                    }
            );
        } catch (IOException e) {
            log("❌ 着色失败: " + e.getMessage());
            logger.error("Colorization failed", e);
            isColorizing = false;
            progressBar.setVisible(false);
        }
    }

    @FXML
    private void onExportPngClick() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("导出为PNG");
        fileChooser.setInitialFileName("artwork_" + System.currentTimeMillis() + ".png");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("PNG 图片", "*.png")
        );

        File file = fileChooser.showSaveDialog(drawingCanvas.getScene().getWindow());
        if (file != null) {
            try {
                saveCanvasToFile(file);
                log("💾 已导出为PNG: " + file.getAbsolutePath());
                updateStatus("已导出PNG");
            } catch (IOException e) {
                log("❌ 导出失败: " + e.getMessage());
                logger.error("Failed to export PNG", e);
            }
        }
    }

    @FXML
    private void onZoomInClick() {
        zoomLevel += 0.1;
        if (zoomLevel > 2.0) zoomLevel = 2.0;
        updateZoomDisplay();
        log("🔍+ 放大到 " + String.format("%.0f%%", zoomLevel * 100));
    }

    @FXML
    private void onZoomOutClick() {
        zoomLevel -= 0.1;
        if (zoomLevel < 0.25) zoomLevel = 0.25;
        updateZoomDisplay();
        log("🔍- 缩小到 " + String.format("%.0f%%", zoomLevel * 100));
    }

    @FXML
    private void onFitScreenClick() {
        zoomLevel = 1.0;
        updateZoomDisplay();
        log("适应屏幕 (100%)");
    }

    @FXML
    private void onNewLayerClick() {
        String layerName = "图层 " + (layers.size() + 1);
        layers.add(layerName);
        layerListView.getItems().add(layerName);
        layerListView.getSelectionModel().select(layerName);
        currentLayer = layerName;
        log("📑 新建图层: " + layerName);
    }

    private void saveCanvasToFile(File file) throws IOException {
        WritableImage writableImage = new WritableImage(
                (int)drawingCanvas.getWidth(),
                (int)drawingCanvas.getHeight()
        );
        drawingCanvas.snapshot(null, writableImage);

        BufferedImage bufferedImage = new BufferedImage(
                (int)writableImage.getWidth(),
                (int)writableImage.getHeight(),
                BufferedImage.TYPE_INT_RGB
        );

        for (int y = 0; y < writableImage.getHeight(); y++) {
            for (int x = 0; x < writableImage.getWidth(); x++) {
                int color = (int)(long)writableImage.getPixelReader().getArgb(x, y);
                bufferedImage.setRGB(x, y, color);
            }
        }

        ImageIO.write(bufferedImage, "png", file);
    }

    private void saveState() {
        WritableImage snapshot = new WritableImage(
                (int)drawingCanvas.getWidth(),
                (int)drawingCanvas.getHeight()
        );
        drawingCanvas.snapshot(null, snapshot);
        undoStack.push(snapshot);
        redoStack.clear();

        if (undoStack.size() > 50) {
            undoStack.remove(0);
        }
    }

    private void updateZoomDisplay() {
        zoomLabel.setText(String.format("%.0f%%", zoomLevel * 100));
    }

    private void updateStatus(String status) {
        statusLabel.setText(status);
    }

    private void log(String message) {
        String timestamp = new SimpleDateFormat("HH:mm:ss").format(new Date());
        String logMessage = "[" + timestamp + "] " + message + "\n";
        logArea.appendText(logMessage);
    }
}
