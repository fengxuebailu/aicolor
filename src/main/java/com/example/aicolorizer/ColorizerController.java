package com.example.aicolorizer;

import com.example.aicolorizer.config.AppConfig;
import com.example.aicolorizer.engine.*;
import com.example.aicolorizer.model.ColorizerProject;
import com.example.aicolorizer.service.FileService;
import com.example.aicolorizer.service.ImageEditService;
import com.example.aicolorizer.service.ReplicateService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TouchEvent;
import javafx.scene.input.TouchPoint;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * 主控制器 - 专业级版本
 * 集成高级绘图引擎、防误触、手势识别等功能
 *
 * 管理UI交互和业务逻辑，支持：
 * - 专业级笔刷系统
 * - 低延迟渲染
 * - 无限图层管理
 * - 防误触与手势识别
 */
public class ColorizerController {
    private static final Logger logger = LoggerFactory.getLogger(ColorizerController.class);

    // === 核心引擎 ===
    private BrushEngine brushEngine;
    private LowLatencyRenderer lowLatencyRenderer;
    private LayerManager layerManager;
    private PalmRejectionEngine palmRejectionEngine;
    private GestureRecognizer gestureRecognizer;

    // === 模型和服务 ===
    private ColorizerProject project;
    private ReplicateService replicateService;
    private boolean isDrawing = false;
    private double lastX, lastY;

    // === 编辑工具状态 ===
    private enum Tool {
        BRUSH, ERASER, ERASER_ADVANCED, WATERCOLOR, OIL_PAINT, PENCIL, NONE
    }
    private Tool currentTool = Tool.NONE;
    private double brushSize = 20.0;
    private double brushHardness = 50.0;  // 0-100
    private double brushOpacity = 100.0;  // 0-100
    private Color brushColor = Color.BLACK;
    private double currentZoom = 1.0;

    // === 笔迹相关 ===
    private boolean isStrokeActive = false;
    private long lastTouchTime = 0;

    // === FXML Controls ===
    @FXML private Label titleLabel;
    @FXML private ImageView originalImageView;
    @FXML private ImageView colorizedImageView;
    @FXML private Canvas editCanvas;
    @FXML private Label statusLabel;
    @FXML private TextArea logArea;
    @FXML private ProgressBar progressBar;
    @FXML private TabPane tabPane;
    @FXML private Tab colorizeTab;
    @FXML private Tab editTab;

    // === 工具栏按钮 ===
    @FXML private Button uploadButton;
    @FXML private Button importButton;
    @FXML private Button colorizeButton;
    @FXML private Button exportButton;
    @FXML private Button undoButton;
    @FXML private Button redoButton;
    @FXML private Button configButton;

    // === 编辑工具 ===
    @FXML private Button brushButton;
    @FXML private Button eraserButton;
    @FXML private Button clearCanvasButton;
    @FXML private Button brushEditButton;
    @FXML private Button eraserEditButton;
    @FXML private ColorPicker colorPickerButton;
    @FXML private Slider brushSizeSlider;
    @FXML private Label brushSizeLabel;
    @FXML private Slider brushHardnessSlider;
    @FXML private Label brushHardnessLabel;
    @FXML private Slider opacitySlider;
    @FXML private Label opacityLabel;
    @FXML private Label colorHexLabel;
    @FXML private Label toolInfoLabel;
    @FXML private Button applyEditsButton;
    @FXML private Button discardEditsButton;

    // === 调整面板 ===
    @FXML private Slider brightnessSlider;
    @FXML private Slider contrastSlider;
    @FXML private Slider saturationSlider;
    @FXML private Label brightnessLabel;
    @FXML private Label contrastLabel;
    @FXML private Label saturationLabel;
    @FXML private Button resetAdjustmentsButton;

    // === 右侧信息面板 ===
    @FXML private Label mousePositionLabel;

    // === 缩放和导航 ===
    @FXML private ComboBox<String> zoomComboBox;
    @FXML private Label zoomLabel;

    @FXML
    public void initialize() {
        logger.info("Initializing ColorizerController - Professional Edition");

        try {
            // 初始化模型和服务
            this.replicateService = new ReplicateService();
            this.project = new ColorizerProject();

            // 初始化高级绘图引擎
            this.brushEngine = BrushEngine.getInstance();
            this.gestureRecognizer = GestureRecognizer.getInstance();
            this.palmRejectionEngine = PalmRejectionEngine.getInstance();
            this.layerManager = LayerManager.getInstance(1200, 700);

            // 初始化UI
            initializeUI();
            initializeEventHandlers();
            initializeEditCanvas();
            initializeAdvancedDrawingEngine();

            // 立即启用绘图模式（用户可以直接开始创作）
            enableDrawingMode();

            logger.info("ColorizerController initialized successfully - All engines ready");
        } catch (Exception e) {
            logger.error("Failed to initialize ColorizerController", e);
            updateLog("❌ 初始化失败: " + e.getMessage());
        }
    }

    /**
     * 启用绘图模式 - 用户可以立即开始绘图，无需先打开图片
     */
    private void enableDrawingMode() {
        editTab.setDisable(false);
        colorizeButton.setDisable(false);
        exportButton.setDisable(false);
        undoButton.setDisable(false);
        redoButton.setDisable(false);
        statusLabel.setText("✓ 就绪，可以开始绘图");
        updateLog("✨ 应用已准备就绪！点击左侧工具开始创作，随时可用 AI 上色");
    }

    /**
     * 初始化高级绘图引擎
     */
    private void initializeAdvancedDrawingEngine() {
        // 初始化低延迟渲染器
        this.lowLatencyRenderer = LowLatencyRenderer.getInstance(editCanvas);

        // 添加手势监听器
        gestureRecognizer.addGestureListener(this::handleGestureRecognized);

        // 设置为水彩笔为默认笔刷
        brushEngine.setBrushType(BrushEngine.BrushType.WATERCOLOR);

        logger.info("Advanced drawing engines initialized");
        updateLog("✅ 高级绘图引擎已初始化");
    }

    /**
     * 处理手势识别事件
     */
    private void handleGestureRecognized(GestureRecognizer.GestureEvent event) {
        switch (event.type) {
            case DOUBLE_TAP:
                onUndoButtonClick();
                updateLog("🔄 双指轻击：撤销");
                break;
            case TRIPLE_SWIPE_DOWN:
                onRedoButtonClick();
                updateLog("🔄 三指下滑：重做");
                break;
            case TRIPLE_SWIPE_UP:
                onClearCanvasButtonClick();
                updateLog("🗑️ 三指上滑：清空画布");
                break;
            case LONG_PRESS:
                onColorPicking(event);
                updateLog("🎨 长按：取色模式");
                break;
            case QUAD_TAP:
                resetToHome();
                updateLog("🏠 四指轻击：返回首屏");
                break;
            default:
                break;
        }
    }

    /**
     * 颜色取色处理
     */
    private void onColorPicking(GestureRecognizer.GestureEvent event) {
        // 这个可以在后续实现触笔取色的完整逻辑
        updateLog("💡 取色功能已激活");
    }

    /**
     * 返回首屏
     */
    private void resetToHome() {
        colorizeButton.setDisable(true);
        exportButton.setDisable(true);
        editTab.setDisable(true);
        originalImageView.setImage(null);
        colorizedImageView.setImage(null);
        updateLog("已返回首屏");
    }

    private void initializeUI() {
        // 隐藏日志区域
        logArea.setStyle("-fx-control-inner-background: #f5f5f5;");
        logArea.setWrapText(true);

        // 初始化进度条
        progressBar.setVisible(false);

        // 设置标题
        titleLabel.setText("🎨 AI Colorizer - 绘图工具");

        // 注意：按钮启用在 enableDrawingMode() 中处理

        // 初始化画笔尺寸滑块（扩展到 300px）
        brushSizeSlider.setMin(1);
        brushSizeSlider.setMax(300);
        brushSizeSlider.setValue(20);
        brushSizeSlider.setShowTickLabels(true);
        brushSizeSlider.setShowTickMarks(true);
        brushSizeLabel.setText("20 px");

        // 初始化笔刷硬度滑块（0-100 代表 0%-100%）
        brushHardnessSlider.setMin(0);
        brushHardnessSlider.setMax(100);
        brushHardnessSlider.setValue(50);
        brushHardnessLabel.setText("硬度: 50%");

        // 初始化不透明度滑块
        opacitySlider.setMin(0);
        opacitySlider.setMax(100);
        opacitySlider.setValue(100);
        opacityLabel.setText("流量: 100%");

        // 初始化调整滑块
        brightnessSlider.setMin(0.5);
        brightnessSlider.setMax(2.0);
        brightnessSlider.setValue(1.0);
        brightnessLabel.setText("1.00");

        contrastSlider.setMin(0.5);
        contrastSlider.setMax(2.0);
        contrastSlider.setValue(1.0);
        contrastLabel.setText("1.00");

        saturationSlider.setMin(0.0);
        saturationSlider.setMax(2.0);
        saturationSlider.setValue(1.0);
        saturationLabel.setText("1.00");

        // 初始化颜色选择器
        colorPickerButton.setValue(Color.BLACK);
        colorHexLabel.setText("#000000");

        // 初始化缩放选项
        if (zoomComboBox != null) {
            zoomComboBox.getItems().addAll("50%", "75%", "100%", "125%", "150%", "200%", "Fit");
            zoomComboBox.setValue("100%");
            zoomLabel.setText("100%");
        }

        // 初始化图片信息标签
        mousePositionLabel.setText("X: 0, Y: 0");

        // 初始化工具提示
        toolInfoLabel.setText("选择工具开始编辑");

        // 初始化编辑工具按钮样式
        brushEditButton.setStyle("-fx-padding: 6 12;");
        eraserEditButton.setStyle("-fx-padding: 6 12;");
    }

    private void initializeEventHandlers() {
        // 画笔尺寸变化 - 同步到 BrushEngine
        brushSizeSlider.valueProperty().addListener((obs, old, newVal) -> {
            brushSize = newVal.doubleValue();
            brushSizeLabel.setText(String.format("%.0f px", brushSize));

            // 更新 BrushEngine 参数
            BrushEngine.BrushParams params = brushEngine.getCurrentParams();
            params.size = (float) brushSize;
            brushEngine.setParams(params);
        });

        // 笔刷硬度变化 - 同步到 BrushEngine
        brushHardnessSlider.valueProperty().addListener((obs, old, newVal) -> {
            brushHardness = newVal.doubleValue();
            brushHardnessLabel.setText(String.format("硬度: %.0f%%", brushHardness));

            // 更新 BrushEngine 参数
            BrushEngine.BrushParams params = brushEngine.getCurrentParams();
            params.hardness = (float) (brushHardness / 100.0);
            brushEngine.setParams(params);
        });

        // 不透明度/流量变化 - 同步到 BrushEngine
        opacitySlider.valueProperty().addListener((obs, old, newVal) -> {
            brushOpacity = newVal.doubleValue();
            opacityLabel.setText(String.format("流量: %.0f%%", brushOpacity));

            // 更新 BrushEngine 参数
            BrushEngine.BrushParams params = brushEngine.getCurrentParams();
            params.flow = (float) (brushOpacity / 100.0);
            brushEngine.setParams(params);
        });

        // 颜色选择 - 更新笔刷颜色
        colorPickerButton.valueProperty().addListener((obs, old, newVal) -> {
            brushColor = newVal;
            colorHexLabel.setText(colorToHex(brushColor));
            showColorInfo();  // 显示颜色信息
        });

        // 缩放级别选择
        if (zoomComboBox != null) {
            zoomComboBox.setOnAction(event -> {
                String selected = zoomComboBox.getValue();
                if (selected != null) {
                    applyZoom(selected);
                }
            });
        }

        // 调整滑块
        brightnessSlider.valueProperty().addListener((obs, old, newVal) -> {
            brightnessLabel.setText(String.format("%.2f", newVal.doubleValue()));
            applyAdjustments();
        });

        contrastSlider.valueProperty().addListener((obs, old, newVal) -> {
            contrastLabel.setText(String.format("%.2f", newVal.doubleValue()));
            applyAdjustments();
        });

        saturationSlider.valueProperty().addListener((obs, old, newVal) -> {
            saturationLabel.setText(String.format("%.2f", newVal.doubleValue()));
            applyAdjustments();
        });

        // 标签页变化
        tabPane.getSelectionModel().selectedIndexProperty().addListener((obs, old, newVal) -> {
            if (newVal.intValue() == 1) { // 编辑标签页
                redrawEditCanvas();
                updateLog("已切换到手工编辑标签页");
            }
        });
    }

    private void initializeEditCanvas() {
        editCanvas.setOnMousePressed(this::handleCanvasMousePressed);
        editCanvas.setOnMouseDragged(this::handleCanvasMouseDragged);
        editCanvas.setOnMouseReleased(this::handleCanvasMouseReleased);
        editCanvas.setOnMouseMoved(this::handleCanvasMouseMoved);

        // 触摸事件支持（用于触笔设备）
        editCanvas.setOnTouchPressed(this::handleCanvasTouchPressed);
        editCanvas.setOnTouchMoved(this::handleCanvasTouchMoved);
        editCanvas.setOnTouchReleased(this::handleCanvasTouchReleased);
    }

    private void handleCanvasMouseMoved(MouseEvent event) {
        int x = (int) event.getX();
        int y = (int) event.getY();
        mousePositionLabel.setText(String.format("X: %d, Y: %d", x, y));
    }

    /**
     * 触摸按下事件处理
     */
    private void handleCanvasTouchPressed(TouchEvent event) {
        gestureRecognizer.onTouchPressed(event);

        for (TouchPoint point : event.getTouchPoints()) {
            // 防误触检测
            if (palmRejectionEngine.isPalmTouch(event, point)) {
                logger.debug("Palm touch detected and rejected");
                continue;
            }

            // 标记手掌区域（用于建立禁用区）
            palmRejectionEngine.markDrawingActive(point);

            if (event.getTouchPoints().size() == 1) {
                // 单点触摸 - 开始绘画
                isStrokeActive = true;
                lastTouchTime = System.currentTimeMillis();
                lowLatencyRenderer.beginStroke();
            }
        }
    }

    /**
     * 触摸移动事件处理
     */
    private void handleCanvasTouchMoved(TouchEvent event) {
        gestureRecognizer.onTouchMoved(event);

        if (!isStrokeActive || currentTool == Tool.NONE) {
            return;
        }

        for (TouchPoint point : event.getTouchPoints()) {
            if (palmRejectionEngine.isPalmTouch(event, point)) {
                continue;
            }

            // 创建笔迹点
            BrushEngine.StrokePoint strokePoint = new BrushEngine.StrokePoint(
                point.getSceneX(),
                point.getSceneY(),
                1.0f,
                0,  // tiltX
                0   // tiltY
            );

            // 添加到笔迹缓冲区
            brushEngine.addStrokePoint(strokePoint);
            lowLatencyRenderer.addStrokePoint(strokePoint);

            // 实时显示坐标
            mousePositionLabel.setText(String.format("X: %.0f, Y: %.0f, P: %.2f",
                point.getSceneX(), point.getSceneY(), 1.0f));
        }
    }

    /**
     * 触摸释放事件处理
     */
    private void handleCanvasTouchReleased(TouchEvent event) {
        gestureRecognizer.onTouchReleased(event);

        if (isStrokeActive) {
            isStrokeActive = false;
            lowLatencyRenderer.endStroke();

            // 计算笔迹用时
            long duration = System.currentTimeMillis() - lastTouchTime;
            logger.debug("Stroke completed in {}ms", duration);
        }

        // 清理触点记录
        for (TouchPoint point : event.getTouchPoints()) {
            palmRejectionEngine.removeTouchPoint(point.getId());
        }
    }

    /**
     * 初始化快捷键
     */
    private void initializeKeyboardShortcuts() {
        // Ctrl+Z 撤销
        // Ctrl+Y 重做
        // 这个需要在Scene级别处理，在 MainApplication 中设置
        logger.info("快捷键已初始化（Ctrl+Z/Ctrl+Y）");
    }

    // === 文件操作 ===

    @FXML
    protected void onUploadButtonClick() {
        logger.info("Create blank canvas button clicked");

        // 创建新的空白画布（1200x700）
        createBlankCanvas();
    }

    /**
     * 导入图片按钮处理
     */
    @FXML
    protected void onImportButtonClick() {
        logger.info("Import button clicked");

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("选择线稿图片");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("图片文件", "*.png", "*.jpg", "*.jpeg"),
            new FileChooser.ExtensionFilter("所有文件", "*.*")
        );

        File selectedFile = fileChooser.showOpenDialog(importButton.getScene().getWindow());
        if (selectedFile != null) {
            loadImageFile(selectedFile);
        }
    }

    /**
     * 创建空白画布
     */
    private void createBlankCanvas() {
        logger.info("Creating blank canvas");

        try {
            // 创建1200x700的白色空白图片
            javafx.scene.image.WritableImage blankImage = new javafx.scene.image.WritableImage(1200, 700);
            javafx.scene.image.PixelWriter writer = blankImage.getPixelWriter();

            // 填充白色背景
            for (int y = 0; y < 700; y++) {
                for (int x = 0; x < 1200; x++) {
                    writer.setColor(x, y, Color.WHITE);
                }
            }

            // 创建新项目
            project = new ColorizerProject();
            project.setOriginalImage(blankImage);

            // 清除预览
            originalImageView.setImage(blankImage);
            originalImageView.setPreserveRatio(true);
            originalImageView.setFitWidth(400);
            originalImageView.setFitHeight(400);

            colorizedImageView.setImage(null);

            // 清空画布
            GraphicsContext gc = editCanvas.getGraphicsContext2D();
            gc.setFill(Color.WHITE);
            gc.fillRect(0, 0, editCanvas.getWidth(), editCanvas.getHeight());

            statusLabel.setText("✓ 新建空白画布 (1200x700)");
            updateLog("📄 已创建新的空白画布，可以开始绘图");

            logger.info("Blank canvas created successfully");
        } catch (Exception e) {
            logger.error("Failed to create blank canvas", e);
            statusLabel.setText("创建失败: " + e.getMessage());
            updateLog("❌ 错误: " + e.getMessage());
        }
    }

    private void loadImageFile(File file) {
        try {
            logger.info("Loading image: " + file.getAbsolutePath());
            project = new ColorizerProject();
            project.setOriginalFile(file);

            Image image = FileService.loadImage(file);
            project.setOriginalImage(image);

            // 获取图片尺寸信息
            int width = (int) image.getWidth();
            int height = (int) image.getHeight();

            // 设置图片并配置大小缩放 (100% = 400px)
            originalImageView.setImage(image);
            originalImageView.setPreserveRatio(true);
            originalImageView.setFitWidth(400);
            originalImageView.setFitHeight(400);

            // 清除上色后的图片
            colorizedImageView.setImage(null);

            statusLabel.setText("已加载图片: " + file.getName() + " (" + width + "x" + height + ")");
            colorizeButton.setDisable(false);
            updateLog("图片加载成功: " + file.getName() + " (" + width + "x" + height + ")");

            logger.info("Image loaded successfully: " + width + "x" + height);
        } catch (Exception e) {
            logger.error("Failed to load image", e);
            statusLabel.setText("加载失败: " + e.getMessage());
            updateLog("错误: " + e.getMessage());
        }
    }

    @FXML
    protected void onColorizeButtonClick() {
        logger.info("Colorize button clicked");

        if (!replicateService.isConfigured()) {
            showConfigDialog();
            return;
        }

        if (project.getOriginalImage() == null) {
            statusLabel.setText("请先上传图片");
            return;
        }

        disableAllControls(true);
        progressBar.setVisible(true);
        progressBar.setProgress(0);

        replicateService.colorizeImageAsync(
            project.getOriginalFile(),
            this::updateStatus,
            this::onColorizationSuccess,
            this::onColorizationError
        );
    }

    private void onColorizationSuccess(Image colorizedImage) {
        javafx.application.Platform.runLater(() -> {
            project.setColorizedImage(colorizedImage);

            // 设置上色后的图片并配置大小缩放 (100% = 400px)
            colorizedImageView.setImage(colorizedImage);
            colorizedImageView.setPreserveRatio(true);
            colorizedImageView.setFitWidth(400);
            colorizedImageView.setFitHeight(400);

            statusLabel.setText("上色完成！");
            updateLog("AI上色完成");

            // 启用编辑和导出
            editTab.setDisable(false);
            exportButton.setDisable(false);

            disableAllControls(false);
            progressBar.setVisible(false);

            logger.info("Colorization completed successfully");
        });
    }

    private void onColorizationError(String errorMessage) {
        javafx.application.Platform.runLater(() -> {
            statusLabel.setText("上色失败");
            updateLog("错误: " + errorMessage);

            disableAllControls(false);
            progressBar.setVisible(false);

            logger.error("Colorization error: " + errorMessage);
        });
    }

    @FXML
    protected void onExportButtonClick() {
        logger.info("Export button clicked");

        if (project.getEditedImage() == null) {
            statusLabel.setText("没有要导出的图片");
            return;
        }

        try {
            File exportedFile = FileService.exportColorizedImage(project.getEditedImage());
            statusLabel.setText("已导出: " + exportedFile.getName());
            updateLog("图片已导出到: " + exportedFile.getAbsolutePath());

            // 弹出文件位置
            showExportDialog(exportedFile);
        } catch (Exception e) {
            logger.error("Export failed", e);
            statusLabel.setText("导出失败: " + e.getMessage());
            updateLog("导出错误: " + e.getMessage());
        }
    }

    private void showExportDialog(File file) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("导出成功");
        alert.setHeaderText("图片已导出");
        alert.setContentText("文件位置: " + file.getAbsolutePath());

        ButtonType openButton = new ButtonType("打开文件夹");
        ButtonType okButton = new ButtonType("确定");

        alert.getButtonTypes().setAll(openButton, okButton);
        alert.showAndWait().ifPresent(result -> {
            if (result == openButton) {
                try {
                    String path = file.getParent();
                    if (path != null) {
                        Runtime.getRuntime().exec("explorer " + path);
                    }
                } catch (Exception e) {
                    logger.warn("Failed to open file explorer", e);
                }
            }
        });
    }

    // === 编辑功能 ===

    private void redrawEditCanvas() {
        if (project.getColorizedImage() == null) return;

        Image imageToEdit = project.getEditedImage() != null ? project.getEditedImage() : project.getColorizedImage();
        GraphicsContext gc = editCanvas.getGraphicsContext2D();

        // 清空Canvas
        gc.clearRect(0, 0, editCanvas.getWidth(), editCanvas.getHeight());

        // 绘制图像到Canvas
        gc.drawImage(imageToEdit, 0, 0, editCanvas.getWidth(), editCanvas.getHeight());
    }

    @FXML
    protected void onBrushButtonClick() {
        // 显示笔刷类型选择菜单
        showBrushTypeMenu();
    }

    @FXML
    protected void onEraserButtonClick() {
        currentTool = Tool.ERASER;
        brushEngine.setBrushType(BrushEngine.BrushType.ERASER);

        eraserButton.setStyle("-fx-base: #4A90D9;");
        brushButton.setStyle("-fx-base: #ffffff;");
        if (eraserEditButton != null) eraserEditButton.setStyle("-fx-base: #4A90D9;");
        if (brushEditButton != null) brushEditButton.setStyle("-fx-base: #ffffff;");

        toolInfoLabel.setText("🧽 橡皮工具 | 大小: " + (int) brushSize + "px");
        updateLog("✓ 已选择：橡皮擦工具");
    }

    /**
     * 显示笔刷类型菜单
     */
    private void showBrushTypeMenu() {
        ContextMenu menu = new ContextMenu();

        // 添加笔刷类型选项
        addBrushMenuItem(menu, BrushEngine.BrushType.WATERCOLOR, "🌊 水彩笔");
        addBrushMenuItem(menu, BrushEngine.BrushType.OIL_PAINT, "🎨 油画笔");
        addBrushMenuItem(menu, BrushEngine.BrushType.PENCIL, "✏️ 铅笔");
        addBrushMenuItem(menu, BrushEngine.BrushType.PEN, "✍️ 钢笔");
        addBrushMenuItem(menu, BrushEngine.BrushType.MARKER, "🖍️ 马克笔");
        addBrushMenuItem(menu, BrushEngine.BrushType.CIRCLE, "⭕ 圆形笔");
        addBrushMenuItem(menu, BrushEngine.BrushType.AIRBRUSH, "💨 喷枪");

        menu.show(brushButton, javafx.geometry.Side.RIGHT, 0, 0);
    }

    /**
     * 添加笔刷菜单项
     */
    private void addBrushMenuItem(ContextMenu menu, BrushEngine.BrushType type, String label) {
        MenuItem item = new MenuItem(label);
        item.setOnAction(e -> {
            currentTool = Tool.BRUSH;
            brushEngine.setBrushType(type);

            brushButton.setStyle("-fx-base: #4A90D9;");
            eraserButton.setStyle("-fx-base: #ffffff;");
            if (brushEditButton != null) brushEditButton.setStyle("-fx-base: #4A90D9;");
            if (eraserEditButton != null) eraserEditButton.setStyle("-fx-base: #ffffff;");

            toolInfoLabel.setText(label + " | 颜色: " + colorToHex(brushColor) + " | 大小: " + (int) brushSize + "px");
            updateLog("✓ 已选择：" + label);
        });
        menu.getItems().add(item);
    }

    @FXML
    protected void onBrushEditButtonClick() {
        onBrushButtonClick();
    }

    @FXML
    protected void onEraserEditButtonClick() {
        onEraserButtonClick();
    }

    @FXML
    protected void onClearCanvasButtonClick() {
        project.setEditedImage(project.getColorizedImage());
        redrawEditCanvas();
        updateLog("Canvas已清空");
    }

    /**
     * 鼠标按下处理（用于桌面版本）
     */
    private void handleCanvasMousePressed(MouseEvent event) {
        if (currentTool == Tool.NONE) return;

        isDrawing = true;
        lastTouchTime = System.currentTimeMillis();
        lastX = event.getX();
        lastY = event.getY();

        // 模拟触摸事件
        lowLatencyRenderer.beginStroke();
    }

    /**
     * 鼠标拖拽处理 - 使用高级渲染引擎
     */
    private void handleCanvasMouseDragged(MouseEvent event) {
        if (!isDrawing || currentTool == Tool.NONE) return;

        double x = event.getX();
        double y = event.getY();

        // 创建模拟的笔迹点（使用鼠标中键来模拟笔压）
        float pressure = event.isPrimaryButtonDown() ? 1.0f : 0.5f;

        BrushEngine.StrokePoint strokePoint = new BrushEngine.StrokePoint(
            x,
            y,
            pressure
        );

        // 添加到笔迹缓冲区
        brushEngine.addStrokePoint(strokePoint);
        lowLatencyRenderer.addStrokePoint(strokePoint);

        lastX = x;
        lastY = y;

        // 更新鼠标位置显示
        mousePositionLabel.setText(String.format("X: %.0f, Y: %.0f, P: %.2f", x, y, pressure));
    }

    /**
     * 鼠标释放处理
     */
    private void handleCanvasMouseReleased(MouseEvent event) {
        if (isDrawing) {
            isDrawing = false;
            lowLatencyRenderer.endStroke();

            // 计算笔迹用时
            long duration = System.currentTimeMillis() - lastTouchTime;
            logger.debug("Mouse stroke completed in {}ms", duration);

            // 保存画布状态为编辑图像
            Image editedImage = ImageEditService.getCanvasImage(editCanvas);
            project.setEditedImage(editedImage);
        }
    }

    @FXML
    protected void onApplyEditsButtonClick() {
        Image editedImage = ImageEditService.getCanvasImage(editCanvas);
        project.setEditedImage(editedImage);
        statusLabel.setText("编辑已应用");
        updateLog("编辑已保存");
    }

    @FXML
    protected void onDiscardEditsButtonClick() {
        redrawEditCanvas();
        statusLabel.setText("编辑已撤销");
        updateLog("编辑已撤销");
    }

    @FXML
    protected void onUndoButtonClick() {
        if (project.canUndo()) {
            project.undo();
            colorizedImageView.setImage(project.getEditedImage());
            updateLog("撤销操作");
        }
    }

    @FXML
    protected void onRedoButtonClick() {
        if (project.canRedo()) {
            project.redo();
            colorizedImageView.setImage(project.getEditedImage());
            updateLog("重做操作");
        }
    }

    // === 调整功能 ===

    private void applyAdjustments() {
        if (project.getColorizedImage() == null) return;

        Image image = project.getColorizedImage();

        // 按顺序应用调整
        double brightness = brightnessSlider.getValue();
        double contrast = contrastSlider.getValue();
        double saturation = saturationSlider.getValue();

        if (brightness != 1.0) {
            image = ImageEditService.adjustBrightness(image, brightness);
        }
        if (contrast != 1.0) {
            image = ImageEditService.adjustContrast(image, contrast);
        }
        if (saturation != 1.0) {
            image = ImageEditService.adjustSaturation(image, saturation);
        }

        colorizedImageView.setImage(image);
    }

    @FXML
    protected void onResetAdjustmentsButtonClick() {
        brightnessSlider.setValue(1.0);
        contrastSlider.setValue(1.0);
        saturationSlider.setValue(1.0);
        colorizedImageView.setImage(project.getColorizedImage());
        updateLog("调整已重置");
    }

    // === 配置 ===

    @FXML
    protected void onConfigButtonClick() {
        showConfigDialog();
    }

    private void showConfigDialog() {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("API配置");
        dialog.setHeaderText("配置Replicate API Token");

        TextField tokenField = new TextField();
        tokenField.setPrefWidth(400);
        tokenField.setPromptText("输入你的API Token");

        String currentToken = AppConfig.getInstance().getReplicateApiToken();
        if (currentToken != null && !currentToken.isEmpty()) {
            tokenField.setText("***已配置***");
        }

        VBox content = new VBox(10);
        content.setPadding(new javafx.geometry.Insets(10));
        content.getChildren().addAll(
            new Label("从 https://replicate.com/account/api-tokens 获取 API Token"),
            tokenField
        );

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK && !tokenField.getText().equals("***已配置***")) {
                return tokenField.getText();
            }
            return null;
        });

        dialog.showAndWait().ifPresent(token -> {
            AppConfig.getInstance().setReplicateApiToken(token);
            statusLabel.setText("API Token已保存");
            updateLog("API配置已更新");
            logger.info("API Token configured");
        });
    }

    // === 辅助方法 ===

    private void updateStatus(String message) {
        javafx.application.Platform.runLater(() -> {
            statusLabel.setText(message);
            updateLog(message);
        });
    }

    private void updateLog(String message) {
        javafx.application.Platform.runLater(() -> {
            logArea.appendText("[" + java.time.LocalTime.now() + "] " + message + "\n");
        });
    }

    // === 新奇功能 ===

    /**
     * 获取当前笔刷颜色的十六进制值
     */
    private String colorToHex(Color color) {
        return String.format("#%02X%02X%02X",
            (int) (color.getRed() * 255),
            (int) (color.getGreen() * 255),
            (int) (color.getBlue() * 255)
        );
    }

    /**
     * 显示当前笔刷颜色信息
     */
    private void showColorInfo() {
        String colorHex = colorToHex(brushColor);
        updateLog("当前颜色: " + colorHex + " | 笔刷大小: " + (int)brushSize + "px");
    }

    /**
     * 预览笔刷效果
     */
    public void onBrushPreview() {
        showColorInfo();
        updateLog("💡 提示：选择合适的笔刷大小可以获得更好的绘画体验");
    }

    /**
     * 应用缩放级别
     */
    private void applyZoom(String zoomLevel) {
        try {
            double zoomValue;
            if ("Fit".equals(zoomLevel)) {
                // 自动调整大小 - 移除fitWidth/fitHeight限制
                originalImageView.setFitWidth(Double.MAX_VALUE);
                originalImageView.setFitHeight(Double.MAX_VALUE);
                colorizedImageView.setFitWidth(Double.MAX_VALUE);
                colorizedImageView.setFitHeight(Double.MAX_VALUE);
                zoomValue = 1.0;
                zoomLabel.setText("Fit");
            } else {
                // 移除百分号并转换
                String percentStr = zoomLevel.replace("%", "");
                zoomValue = Double.parseDouble(percentStr) / 100.0;
                zoomLabel.setText(zoomLevel);

                // 根据缩放比例调整ImageView大小 (基础大小400)
                double baseSize = 400;
                double newSize = baseSize * zoomValue;
                originalImageView.setFitWidth(newSize);
                originalImageView.setFitHeight(newSize);
                colorizedImageView.setFitWidth(newSize);
                colorizedImageView.setFitHeight(newSize);
            }

            currentZoom = zoomValue;
            updateLog("缩放级别已更改为: " + zoomLevel);

            // 重绘Canvas
            redrawEditCanvas();
        } catch (NumberFormatException e) {
            logger.warn("Invalid zoom level: " + zoomLevel);
        }
    }

    private void disableAllControls(boolean disabled) {
        uploadButton.setDisable(disabled);
        colorizeButton.setDisable(disabled);
        exportButton.setDisable(disabled);
        brushButton.setDisable(disabled);
        eraserButton.setDisable(disabled);
        clearCanvasButton.setDisable(disabled);
        applyEditsButton.setDisable(disabled);
        discardEditsButton.setDisable(disabled);
        undoButton.setDisable(disabled);
        redoButton.setDisable(disabled);
    }
}
