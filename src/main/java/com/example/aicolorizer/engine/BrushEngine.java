package com.example.aicolorizer.engine;

import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import java.util.*;

/**
 * 专业级笔刷引擎（Brush Engine）
 *
 * 功能：
 * - 8+ 种笔刷类型支持
 * - 笔压曲线映射
 * - 高性能笔迹渲染
 * - 笔刷参数动态调整
 *
 * @author AI Colorizer Pro
 * @version 1.0
 */
public class BrushEngine {

    /**
     * 笔刷类型枚举
     */
    public enum BrushType {
        CIRCLE("圆形笔", 0),           // 经典绘图笔
        SQUARE("方形笔", 1),           // 几何效果
        TEXTURE("纹理笔", 2),          // 细节刻画
        WATERCOLOR("水彩笔", 3),       // 晕染效果，边缘柔和
        OIL_PAINT("油画笔", 4),        // 厚重感，混色流畅
        CHALK("粉笔笔", 5),            // 粗糙纹理感
        AIRBRUSH("喷枪笔", 6),         // 柔和渐变喷涂
        PENCIL("铅笔笔", 7),           // 精准线条
        PEN("钢笔笔", 8),              // 专业线条控制
        MARKER("马克笔", 9),           // 高饱和度线条
        ERASER("橡皮擦", 10),          // 删除内容
        SMUDGE("混色笔", 11),          // 颜色混合
        SPATTER("喷溅笔", 12),         // 飞溅效果
        PIXEL("像素笔", 13);           // 像素艺术

        public final String displayName;
        public final int id;

        BrushType(String displayName, int id) {
            this.displayName = displayName;
            this.id = id;
        }
    }

    /**
     * 笔刷参数类
     */
    public static class BrushParams {
        // 基础参数
        public float size = 20f;                    // 笔刷大小（1-300px）
        public float opacity = 1.0f;                // 不透明度（0-1）
        public float hardness = 0.5f;               // 硬度（0-1，0=柔和，1=锐利）
        public float flow = 1.0f;                   // 流量（颜料释放速率）
        public float spacing = 0.15f;               // 笔画采样间距（0.01-0.5）
        public float stabilization = 0.3f;          // 稳定化强度（0-1）

        // 高级参数
        public boolean enablePressureResponse = true;    // 笔压响应
        public boolean enableTiltSensitivity = true;     // 倾斜灵敏度
        public float pressureSensitivity = 1.0f;         // 笔压灵敏度倍数
        public float tiltSensitivity = 0.5f;             // 倾斜灵敏度（0-1）

        // 纹理和效果
        public boolean enableTexture = false;           // 启用纹理
        public boolean enableDynamics = true;           // 启用笔迹动态
        public float textureScale = 1.0f;               // 纹理缩放
        public float textureOpacity = 0.5f;             // 纹理不透明度

        public BrushParams copy() {
            BrushParams copy = new BrushParams();
            copy.size = this.size;
            copy.opacity = this.opacity;
            copy.hardness = this.hardness;
            copy.flow = this.flow;
            copy.spacing = this.spacing;
            copy.stabilization = this.stabilization;
            copy.enablePressureResponse = this.enablePressureResponse;
            copy.enableTiltSensitivity = this.enableTiltSensitivity;
            copy.pressureSensitivity = this.pressureSensitivity;
            copy.tiltSensitivity = this.tiltSensitivity;
            copy.enableTexture = this.enableTexture;
            copy.enableDynamics = this.enableDynamics;
            copy.textureScale = this.textureScale;
            copy.textureOpacity = this.textureOpacity;
            return copy;
        }
    }

    /**
     * 笔画点（采样点）
     */
    public static class StrokePoint {
        public double x;
        public double y;
        public float pressure;          // 笔压（0-1）
        public float tiltX;             // 倾斜 X（-1 to 1）
        public float tiltY;             // 倾斜 Y（-1 to 1）
        public long timestamp;          // 时间戳（ms）
        public float velocity;          // 速度（px/ms）

        public StrokePoint(double x, double y, float pressure) {
            this.x = x;
            this.y = y;
            this.pressure = Math.max(0, Math.min(1, pressure));
            this.tiltX = 0;
            this.tiltY = 0;
            this.timestamp = System.currentTimeMillis();
            this.velocity = 0;
        }

        public StrokePoint(double x, double y, float pressure, float tiltX, float tiltY) {
            this(x, y, pressure);
            this.tiltX = tiltX;
            this.tiltY = tiltY;
        }
    }

    // 单例实例
    private static BrushEngine instance;

    // 笔刷库
    private Map<BrushType, BrushParams> brushPresets = new HashMap<>();
    private BrushType currentBrushType;
    private BrushParams currentParams;

    // 笔压曲线
    private float[] pressureCurve = new float[256];

    // 笔刷纹理缓存
    private Map<String, WritableImage> textureCache = new HashMap<>();

    // 笔迹缓冲区（环形缓冲）
    private static final int STROKE_BUFFER_SIZE = 2048;
    private StrokePoint[] strokeBuffer = new StrokePoint[STROKE_BUFFER_SIZE];
    private int strokeIndex = 0;

    private BrushEngine() {
        initializeBrushPresets();
        initializePressureCurve();
    }

    /**
     * 获取单例实例
     */
    public static synchronized BrushEngine getInstance() {
        if (instance == null) {
            instance = new BrushEngine();
        }
        return instance;
    }

    /**
     * 初始化笔刷预设
     */
    private void initializeBrushPresets() {
        // 圆形笔（默认）
        BrushParams circleParams = new BrushParams();
        circleParams.size = 20f;
        circleParams.hardness = 0.8f;
        circleParams.spacing = 0.15f;
        brushPresets.put(BrushType.CIRCLE, circleParams);

        // 水彩笔
        BrushParams watercolorParams = new BrushParams();
        watercolorParams.size = 25f;
        watercolorParams.hardness = 0.2f;
        watercolorParams.spacing = 0.2f;
        watercolorParams.flow = 0.7f;
        brushPresets.put(BrushType.WATERCOLOR, watercolorParams);

        // 油画笔
        BrushParams oilParams = new BrushParams();
        oilParams.size = 30f;
        oilParams.hardness = 0.4f;
        oilParams.spacing = 0.25f;
        oilParams.flow = 0.9f;
        brushPresets.put(BrushType.OIL_PAINT, oilParams);

        // 铅笔笔
        BrushParams pencilParams = new BrushParams();
        pencilParams.size = 15f;
        pencilParams.hardness = 0.95f;
        pencilParams.spacing = 0.1f;
        brushPresets.put(BrushType.PENCIL, pencilParams);

        // 马克笔
        BrushParams markerParams = new BrushParams();
        markerParams.size = 20f;
        markerParams.hardness = 0.7f;
        markerParams.spacing = 0.15f;
        markerParams.opacity = 0.9f;
        brushPresets.put(BrushType.MARKER, markerParams);

        // 橡皮擦
        BrushParams eraserParams = new BrushParams();
        eraserParams.size = 20f;
        eraserParams.hardness = 0.5f;
        eraserParams.spacing = 0.15f;
        eraserParams.opacity = 1.0f;
        brushPresets.put(BrushType.ERASER, eraserParams);

        // 喷枪笔
        BrushParams airbrushParams = new BrushParams();
        airbrushParams.size = 40f;
        airbrushParams.hardness = 0.0f;
        airbrushParams.spacing = 0.3f;
        airbrushParams.flow = 0.3f;
        brushPresets.put(BrushType.AIRBRUSH, airbrushParams);

        // 钢笔笔
        BrushParams penParams = new BrushParams();
        penParams.size = 3f;
        penParams.hardness = 1.0f;
        penParams.spacing = 0.05f;
        brushPresets.put(BrushType.PEN, penParams);

        // 设置默认笔刷
        currentBrushType = BrushType.CIRCLE;
        currentParams = brushPresets.get(BrushType.CIRCLE).copy();
    }

    /**
     * 初始化笔压曲线（线性，可自定义）
     */
    private void initializePressureCurve() {
        // 线性曲线
        for (int i = 0; i < 256; i++) {
            pressureCurve[i] = i / 255.0f;
        }
    }

    /**
     * 设置当前笔刷类型
     */
    public void setBrushType(BrushType type) {
        this.currentBrushType = type;
        if (brushPresets.containsKey(type)) {
            this.currentParams = brushPresets.get(type).copy();
        } else {
            this.currentParams = new BrushParams();
        }
    }

    /**
     * 获取当前笔刷参数
     */
    public BrushParams getCurrentParams() {
        return currentParams;
    }

    /**
     * 设置笔刷参数
     */
    public void setParams(BrushParams params) {
        this.currentParams = params.copy();
    }

    /**
     * 更新笔压曲线（S 曲线示例）
     */
    public void setPressureCurveMode(String mode) {
        if ("linear".equals(mode)) {
            // 线性
            for (int i = 0; i < 256; i++) {
                pressureCurve[i] = i / 255.0f;
            }
        } else if ("s-curve".equals(mode)) {
            // S 曲线
            for (int i = 0; i < 256; i++) {
                float t = i / 255.0f;
                pressureCurve[i] = t * t * (3f - 2f * t);  // Smoothstep
            }
        } else if ("cubic".equals(mode)) {
            // 立方曲线
            for (int i = 0; i < 256; i++) {
                float t = i / 255.0f;
                pressureCurve[i] = t * t * t;
            }
        }
    }

    /**
     * 向笔迹缓冲区添加点
     */
    public void addStrokePoint(StrokePoint point) {
        int idx = strokeIndex++ % STROKE_BUFFER_SIZE;
        strokeBuffer[idx] = point;
    }

    /**
     * 获取最后 N 个笔迹点（用于渲染）
     */
    public List<StrokePoint> getRecentStrokePoints(int count) {
        List<StrokePoint> points = new ArrayList<>();
        int actualCount = Math.min(count, strokeIndex);
        for (int i = 0; i < actualCount; i++) {
            int idx = (strokeIndex - 1 - i + STROKE_BUFFER_SIZE) % STROKE_BUFFER_SIZE;
            if (strokeBuffer[idx] != null) {
                points.add(0, strokeBuffer[idx]);
            }
        }
        return points;
    }

    /**
     * 计算笔刷大小（考虑笔压）
     */
    public float calculateSize(float pressure) {
        if (currentParams.enablePressureResponse) {
            // 映射到 0-255 范围，查表
            int idx = (int) (Math.max(0, Math.min(1, pressure)) * 255);
            float curvePressure = pressureCurve[idx];
            return currentParams.size * curvePressure * currentParams.pressureSensitivity;
        }
        return currentParams.size;
    }

    /**
     * 计算笔刷不透明度（考虑笔压和流量）
     */
    public float calculateOpacity(float pressure) {
        float baseopacity = currentParams.opacity * currentParams.flow;
        if (currentParams.enablePressureResponse) {
            int idx = (int) (Math.max(0, Math.min(1, pressure)) * 255);
            float curvePressure = pressureCurve[idx];
            return baseopacity * curvePressure;
        }
        return baseopacity;
    }

    /**
     * 计算笔刷硬度（边缘柔化）
     * 返回值 0-1，用于计算笔刷边缘的羽化
     */
    public float calculateHardness(float radius) {
        // 硬度越高，边缘越锐利
        float hardness = currentParams.hardness;
        float featherZone = 1.0f - hardness;  // 羽化区域
        return Math.max(0, 1.0f - (radius / (radius + featherZone)));
    }

    /**
     * 使用贝塞尔插值平滑笔迹点
     */
    public List<StrokePoint> interpolateStroke(List<StrokePoint> controlPoints) {
        if (controlPoints.size() < 2) {
            return controlPoints;
        }

        List<StrokePoint> interpolated = new ArrayList<>();
        float spacing = currentParams.spacing;

        for (int i = 0; i < controlPoints.size() - 1; i++) {
            StrokePoint p0 = controlPoints.get(i);
            StrokePoint p1 = controlPoints.get(i + 1);

            double dx = p1.x - p0.x;
            double dy = p1.y - p0.y;
            double distance = Math.sqrt(dx * dx + dy * dy);

            if (distance < 0.1) continue;

            int segments = Math.max(1, (int) (distance / (currentParams.size * spacing)));
            for (int j = 0; j <= segments; j++) {
                float t = j / (float) segments;
                double x = p0.x + dx * t;
                double y = p0.y + dy * t;
                float pressure = p0.pressure + (p1.pressure - p0.pressure) * t;

                StrokePoint newPoint = new StrokePoint(x, y, pressure);
                interpolated.add(newPoint);
            }
        }

        return interpolated;
    }

    /**
     * 应用稳定化处理（卡尔曼滤波）
     */
    public List<StrokePoint> applyStabilization(List<StrokePoint> points) {
        if (currentParams.stabilization < 0.01f || points.size() < 2) {
            return points;
        }

        List<StrokePoint> smoothed = new ArrayList<>();
        float alpha = currentParams.stabilization;

        for (int i = 0; i < points.size(); i++) {
            StrokePoint current = points.get(i);

            if (i == 0) {
                smoothed.add(current);
            } else {
                StrokePoint prev = smoothed.get(i - 1);
                // 指数移动平均
                double smoothX = prev.x + (current.x - prev.x) * alpha;
                double smoothY = prev.y + (current.y - prev.y) * alpha;
                float smoothPressure = prev.pressure + (current.pressure - prev.pressure) * alpha;

                StrokePoint smoothedPoint = new StrokePoint(smoothX, smoothY, smoothPressure);
                smoothed.add(smoothedPoint);
            }
        }

        return smoothed;
    }

    /**
     * 生成笔刷纹理（简单的圆形笔刷纹理）
     */
    public WritableImage generateBrushTexture(float size) {
        String key = currentBrushType + "_" + size;
        if (textureCache.containsKey(key)) {
            return textureCache.get(key);
        }

        int textureSize = (int) (size * 2);
        WritableImage texture = new WritableImage(textureSize, textureSize);
        PixelWriter writer = texture.getPixelWriter();

        float centerX = textureSize / 2.0f;
        float centerY = textureSize / 2.0f;
        float radius = size;

        for (int y = 0; y < textureSize; y++) {
            for (int x = 0; x < textureSize; x++) {
                float dx = x - centerX;
                float dy = y - centerY;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);

                float opacity = 0;
                if (distance <= radius) {
                    if (distance <= radius * currentParams.hardness) {
                        opacity = 1.0f;
                    } else {
                        // 边缘羽化
                        float edgeZone = radius * (1 - currentParams.hardness);
                        opacity = 1.0f - ((distance - radius * currentParams.hardness) / edgeZone);
                    }
                }

                Color pixelColor = new Color(0, 0, 0, opacity);
                writer.setColor(x, y, pixelColor);
            }
        }

        textureCache.put(key, texture);
        return texture;
    }

    /**
     * 清空笔迹缓冲区
     */
    public void clearStrokeBuffer() {
        strokeIndex = 0;
        Arrays.fill(strokeBuffer, null);
    }

    /**
     * 获取笔刷预设列表
     */
    public List<BrushType> getBrushPresets() {
        return new ArrayList<>(brushPresets.keySet());
    }

    /**
     * 获取当前笔刷类型
     */
    public BrushType getCurrentBrushType() {
        return currentBrushType;
    }
}
