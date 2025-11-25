package com.example.aicolorizer;

import com.example.aicolorizer.model.ColorizerProject;
import com.example.aicolorizer.service.FileService;
import com.example.aicolorizer.service.ImageEditService;
import com.example.aicolorizer.service.ReplicateService;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.image.PixelWriter;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * 简化版控制器 - 专注于核心功能
 * 功能：
 * - 导入线稿图片
 * - 使用AI进行着色
 * - 基本的图像编辑（亮度、对比度、饱和度）
 * - 导出结果
 */
public class ColorizerControllerV2 {
    private static final Logger logger = LoggerFactory.getLogger(ColorizerControllerV2.class);

    // === 模型和服务 ===
    private ColorizerProject project;
    private ReplicateService replicateService;

    // === UI Controls ===
    @FXML private Button importButton;
    @FXML private Button undoButton;
    @FXML private Button redoButton;
    @FXML private Button colorizeButton;
    @FXML private Button exportButton;
    @FXML private Button configButton;

    @FXML private ImageView originalImageView;
    @FXML private ImageView colorizedImageView;

    // === 编辑工具 ===
    @FXML private Button brushButton;
    @FXML private Button eraserButton;
    @FXML private Button clearCanvasButton;
    @FXML private ColorPicker colorPickerButton;
    @FXML private Label colorHexLabel;

    // === 笔刷参数 ===
    @FXML private Slider brushSizeSlider;
    @FXML private Label brushSizeLabel;
    @FXML private Slider brushHardnessSlider;
    @FXML private Label brushHardnessLabel;
    @FXML private Slider opacitySlider;
    @FXML private Label opacityLabel;

    // === 图像调整 ===
    @FXML private Slider brightnessSlider;
    @FXML private Label brightnessLabel;
    @FXML private Slider contrastSlider;
    @FXML private Label contrastLabel;
    @FXML private Slider saturationSlider;
    @FXML private Label saturationLabel;

    // === 信息面板 ===
    @FXML private Label statusLabel;
    @FXML private Label mousePositionLabel;
    @FXML private TextArea logArea;
    @FXML private ProgressBar progressBar;

    @FXML
    public void initialize() {
        logger.info("初始化 ColorizerControllerV2");

        try {
            this.project = new ColorizerProject();
            this.replicateService = new ReplicateService();

            // 初始化UI
            initializeUI();
            initializeSliders();
            initializeEventHandlers();

            updateLog("✓ 应用已就绪");
            statusLabel.setText("就绪");

            logger.info("初始化成功");
        } catch (Exception e) {
            logger.error("初始化失败", e);
            updateLog("❌ 初始化失败: " + e.getMessage());
        }
    }

    private void initializeUI() {
        logArea.setWrapText(true);
        progressBar.setVisible(false);

        colorPickerButton.setValue(Color.BLACK);
        colorHexLabel.setText("#000000");

        // 禁用所有编辑功能（直到导入图片）
        disableEditingTools(true);
    }

    private void initializeSliders() {
        brushSizeSlider.setValue(20);
        brushSizeLabel.setText("20");

        brushHardnessSlider.setValue(50);
        brushHardnessLabel.setText("50");

        opacitySlider.setValue(100);
        opacityLabel.setText("100");

        brightnessSlider.setValue(1.0);
        brightnessLabel.setText("1.0");

        contrastSlider.setValue(1.0);
        contrastLabel.setText("1.0");

        saturationSlider.setValue(1.0);
        saturationLabel.setText("1.0");
    }

    private void initializeEventHandlers() {
        // 笔刷尺寸
        brushSizeSlider.valueProperty().addListener((obs, old, newVal) -> {
            brushSizeLabel.setText(String.format("%.0f", newVal.doubleValue()));
        });

        // 笔刷硬度
        brushHardnessSlider.valueProperty().addListener((obs, old, newVal) -> {
            brushHardnessLabel.setText(String.format("%.0f", newVal.doubleValue()));
        });

        // 透明度
        opacitySlider.valueProperty().addListener((obs, old, newVal) -> {
            opacityLabel.setText(String.format("%.0f", newVal.doubleValue()));
        });

        // 亮度
        brightnessSlider.valueProperty().addListener((obs, old, newVal) -> {
            brightnessLabel.setText(String.format("%.2f", newVal.doubleValue()));
            applyImageAdjustments();
        });

        // 对比度
        contrastSlider.valueProperty().addListener((obs, old, newVal) -> {
            contrastLabel.setText(String.format("%.2f", newVal.doubleValue()));
            applyImageAdjustments();
        });

        // 饱和度
        saturationSlider.valueProperty().addListener((obs, old, newVal) -> {
            saturationLabel.setText(String.format("%.2f", newVal.doubleValue()));
            applyImageAdjustments();
        });

        // 颜色选择
        colorPickerButton.valueProperty().addListener((obs, old, newVal) -> {
            colorHexLabel.setText(colorToHex(newVal));
        });
    }

    // === 文件操作 ===

    @FXML
    protected void onImportButtonClick() {
        logger.info("导入图片");
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("选择线稿图片");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("图片文件", "*.png", "*.jpg", "*.jpeg", "*.bmp"),
            new FileChooser.ExtensionFilter("所有文件", "*.*")
        );

        File selectedFile = fileChooser.showOpenDialog(importButton.getScene().getWindow());
        if (selectedFile != null) {
            loadImage(selectedFile);
        }
    }

    private void loadImage(File file) {
        try {
            logger.info("加载图片: " + file.getAbsolutePath());
            Image image = FileService.loadImage(file);

            project = new ColorizerProject();
            project.setOriginalFile(file);
            project.setOriginalImage(image);

            // 显示原始图片
            originalImageView.setImage(image);
            colorizedImageView.setImage(null);

            // 启用AI着色按钮
            colorizeButton.setDisable(false);
            disableEditingTools(false);

            statusLabel.setText("✓ 已加载: " + file.getName());
            updateLog("📄 成功加载图片: " + file.getName() +
                     " (" + (int)image.getWidth() + "×" + (int)image.getHeight() + ")");

            logger.info("图片加载成功");
        } catch (Exception e) {
            logger.error("加载图片失败", e);
            statusLabel.setText("❌ 加载失败");
            updateLog("❌ 错误: " + e.getMessage());
        }
    }

    @FXML
    protected void onColorizeButtonClick() {
        logger.info("开始AI着色");

        if (!replicateService.isConfigured()) {
            showConfigDialog();
            return;
        }

        if (project.getOriginalImage() == null) {
            updateLog("❌ 请先导入图片");
            return;
        }

        disableAllControls(true);
        progressBar.setVisible(true);
        progressBar.setProgress(0);
        statusLabel.setText("⏳ AI着色中...请稍候");

        replicateService.colorizeImageAsync(
            project.getOriginalFile(),
            this::updateStatus,
            this::onColorizationSuccess,
            this::onColorizationError
        );
    }

    private void onColorizationSuccess(Image colorizedImage) {
        Platform.runLater(() -> {
            project.setColorizedImage(colorizedImage);
            colorizedImageView.setImage(colorizedImage);

            statusLabel.setText("✓ 着色完成");
            updateLog("✨ AI着色成功完成!");

            disableAllControls(false);
            progressBar.setVisible(false);
            exportButton.setDisable(false);

            logger.info("着色成功");
        });
    }

    private void onColorizationError(String errorMessage) {
        Platform.runLater(() -> {
            statusLabel.setText("❌ 着色失败");
            updateLog("❌ 着色失败: " + errorMessage);

            disableAllControls(false);
            progressBar.setVisible(false);

            logger.error("着色错误: " + errorMessage);
        });
    }

    @FXML
    protected void onExportButtonClick() {
        logger.info("导出图片");

        Image imageToExport = project.getColorizedImage() != null ?
            project.getColorizedImage() : project.getOriginalImage();

        if (imageToExport == null) {
            updateLog("❌ 没有可导出的图片");
            return;
        }

        try {
            File exportedFile = FileService.exportColorizedImage(imageToExport);
            statusLabel.setText("✓ 已导出: " + exportedFile.getName());
            updateLog("💾 图片已导出到: " + exportedFile.getAbsolutePath());

            logger.info("导出成功: " + exportedFile.getAbsolutePath());
        } catch (Exception e) {
            logger.error("导出失败", e);
            statusLabel.setText("❌ 导出失败");
            updateLog("❌ 错误: " + e.getMessage());
        }
    }

    // === 图像调整 ===

    private void applyImageAdjustments() {
        if (project.getOriginalImage() == null) return;

        try {
            Image adjustedImage = project.getOriginalImage();

            // 依次应用亮度、对比度、饱和度调整
            double brightness = brightnessSlider.getValue();
            if (brightness != 1.0) {
                adjustedImage = ImageEditService.adjustBrightness(adjustedImage, brightness);
            }

            double contrast = contrastSlider.getValue();
            if (contrast != 1.0) {
                adjustedImage = ImageEditService.adjustContrast(adjustedImage, contrast);
            }

            double saturation = saturationSlider.getValue();
            if (saturation != 1.0) {
                adjustedImage = ImageEditService.adjustSaturation(adjustedImage, saturation);
            }

            originalImageView.setImage(adjustedImage);
            project.setEditedImage(adjustedImage);
        } catch (Exception e) {
            logger.error("调整图像失败", e);
        }
    }

    @FXML
    protected void onResetAdjustmentsButtonClick() {
        brightnessSlider.setValue(1.0);
        contrastSlider.setValue(1.0);
        saturationSlider.setValue(1.0);
        originalImageView.setImage(project.getOriginalImage());
        updateLog("🔄 已重置图像调整");
    }

    // === 编辑工具（简化版本，仅用于演示） ===

    @FXML
    protected void onBrushButtonClick() {
        updateLog("🖌️ 选择了画笔工具");
    }

    @FXML
    protected void onEraserButtonClick() {
        updateLog("🧹 选择了橡皮工具");
    }

    @FXML
    protected void onClearCanvasButtonClick() {
        updateLog("🗑️ 清空编辑");
    }

    // === 撤销/重做 ===

    @FXML
    protected void onUndoButtonClick() {
        updateLog("↶ 撤销");
    }

    @FXML
    protected void onRedoButtonClick() {
        updateLog("↷ 重做");
    }

    // === 配置 ===

    @FXML
    protected void onConfigButtonClick() {
        showConfigDialog();
    }

    private void showConfigDialog() {
        TextInputDialog dialog = new TextInputDialog("");
        dialog.setTitle("配置 Replicate API");
        dialog.setHeaderText("设置 Replicate API Token");
        dialog.setContentText("请输入你的 Replicate API Token:");

        dialog.showAndWait().ifPresent(token -> {
            if (!token.trim().isEmpty()) {
                replicateService.setApiToken(token);
                updateLog("✓ API Token 已配置");
                statusLabel.setText("✓ 配置已保存");
            }
        });
    }

    // === 工具方法 ===

    private void disableEditingTools(boolean disable) {
        brushButton.setDisable(disable);
        eraserButton.setDisable(disable);
        clearCanvasButton.setDisable(disable);
        colorizeButton.setDisable(disable);
    }

    private void disableAllControls(boolean disable) {
        importButton.setDisable(disable);
        colorizeButton.setDisable(disable);
        exportButton.setDisable(disable);
    }

    private void updateLog(String message) {
        Platform.runLater(() -> {
            logArea.appendText(message + "\n");
        });
    }

    private void updateStatus(String message) {
        Platform.runLater(() -> {
            statusLabel.setText(message);
        });
    }

    private String colorToHex(Color color) {
        return String.format("#%02X%02X%02X",
            (int) (color.getRed() * 255),
            (int) (color.getGreen() * 255),
            (int) (color.getBlue() * 255));
    }
}
