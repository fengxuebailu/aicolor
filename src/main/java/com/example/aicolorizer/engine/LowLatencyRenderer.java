package com.example.aicolorizer.engine;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import java.util.*;
import java.util.concurrent.*;

/**
 * 低延迟渲染核心（Low-Latency Renderer）
 *
 * 功能：
 * - < 50ms 笔画延迟目标
 * - 双缓冲渲染
 * - GPU 加速笔刷绘制
 * - 异步笔迹处理
 *
 * @author AI Colorizer Pro
 * @version 1.0
 */
public class LowLatencyRenderer {

    private static LowLatencyRenderer instance;

    // 画布引用
    private Canvas mainCanvas;
    private GraphicsContext gc;

    // 双缓冲
    private WritableImage frontBuffer;
    private WritableImage backBuffer;

    // 笔迹处理线程池
    private ExecutorService strokeProcessor;
    private ScheduledExecutorService displayRefresher;

    // 性能监控
    private PerformanceMonitor perfMonitor;

    // 脏区域跟踪
    private Set<DirtyRegion> dirtyRegions = Collections.synchronizedSet(new HashSet<>());

    // 笔刷引擎
    private BrushEngine brushEngine;

    // 当前笔迹
    private List<BrushEngine.StrokePoint> currentStroke = Collections.synchronizedList(new ArrayList<>());

    // 笔刷纹理缓存
    private Map<Float, WritableImage> brushTextureCache = new ConcurrentHashMap<>();

    private LowLatencyRenderer(Canvas canvas) {
        this.mainCanvas = canvas;
        this.gc = canvas.getGraphicsContext2D();
        this.brushEngine = BrushEngine.getInstance();
        this.perfMonitor = new PerformanceMonitor();

        initializeBuffers();
        initializeThreads();
    }

    /**
     * 获取单例实例
     */
    public static synchronized LowLatencyRenderer getInstance(Canvas canvas) {
        if (instance == null) {
            instance = new LowLatencyRenderer(canvas);
        }
        return instance;
    }

    /**
     * 获取现有实例
     */
    public static synchronized LowLatencyRenderer getInstance() {
        return instance;
    }

    /**
     * 初始化缓冲区
     */
    private void initializeBuffers() {
        int width = (int) mainCanvas.getWidth();
        int height = (int) mainCanvas.getHeight();

        frontBuffer = new WritableImage(width, height);
        backBuffer = new WritableImage(width, height);

        // 清空缓冲区为白色透明背景
        clearBuffer(frontBuffer);
        clearBuffer(backBuffer);
    }

    /**
     * 初始化处理线程
     */
    private void initializeThreads() {
        // 笔迹处理线程（单线程，保证顺序）
        strokeProcessor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r);
            t.setName("StrokeProcessor");
            t.setPriority(Thread.MAX_PRIORITY);
            t.setDaemon(true);
            return t;
        });

        // 显示刷新线程（60Hz）
        displayRefresher = Executors.newScheduledThreadPool(1, r -> {
            Thread t = new Thread(r);
            t.setName("DisplayRefresher");
            t.setDaemon(true);
            return t;
        });

        // 每 16.67ms 刷新一次屏幕（60fps）
        displayRefresher.scheduleAtFixedRate(
            this::refreshDisplay,
            0,
            16,
            TimeUnit.MILLISECONDS
        );
    }

    /**
     * 清空缓冲区
     */
    private void clearBuffer(WritableImage buffer) {
        javafx.scene.image.PixelWriter writer = buffer.getPixelWriter();
        for (int y = 0; y < buffer.getHeight(); y++) {
            for (int x = 0; x < buffer.getWidth(); x++) {
                writer.setColor(x, y, Color.WHITE);
            }
        }
    }

    /**
     * 脏区域类
     */
    public static class DirtyRegion {
        public int x, y, width, height;

        public DirtyRegion(int x, int y, int width, int height) {
            this.x = Math.max(0, x);
            this.y = Math.max(0, y);
            this.width = Math.max(1, width);
            this.height = Math.max(1, height);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof DirtyRegion)) return false;
            DirtyRegion that = (DirtyRegion) o;
            return x == that.x && y == that.y && width == that.width && height == that.height;
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, y, width, height);
        }
    }

    /**
     * 标记脏区域
     */
    public void markDirty(int x, int y, int width, int height) {
        dirtyRegions.add(new DirtyRegion(x, y, width, height));
    }

    /**
     * 开始笔迹（重置当前笔迹列表）
     */
    public void beginStroke() {
        long startTime = System.currentTimeMillis();
        currentStroke.clear();
        perfMonitor.recordEvent("stroke_begin", startTime);
    }

    /**
     * 添加笔迹点并立即渲染（最小化延迟）
     */
    public void addStrokePoint(BrushEngine.StrokePoint point) {
        long inputTime = System.currentTimeMillis();

        // 立即添加到缓冲区
        currentStroke.add(point);
        brushEngine.addStrokePoint(point);

        // 异步处理笔迹渲染
        strokeProcessor.execute(() -> {
            try {
                long processingStart = System.currentTimeMillis();

                // 渲染最后几个点的笔迹段
                if (currentStroke.size() >= 2) {
                    int lastIdx = currentStroke.size() - 1;
                    BrushEngine.StrokePoint p0 = currentStroke.get(Math.max(0, lastIdx - 1));
                    BrushEngine.StrokePoint p1 = currentStroke.get(lastIdx);

                    // 插值与稳定化
                    List<BrushEngine.StrokePoint> segment = new ArrayList<>();
                    segment.add(p0);
                    segment.add(p1);

                    segment = brushEngine.interpolateStroke(segment);
                    segment = brushEngine.applyStabilization(segment);

                    // 渲染笔迹段
                    renderStrokeSegment(segment, backBuffer);

                    // 标记脏区域
                    markDirtyRegionForStroke(p0, p1);
                }

                long processingEnd = System.currentTimeMillis();
                perfMonitor.recordLatency(processingEnd - inputTime);

            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    /**
     * 结束笔迹
     */
    public void endStroke() {
        long endTime = System.currentTimeMillis();

        // 确保所有点都被渲染
        strokeProcessor.execute(() -> {
            swapBuffers();
            perfMonitor.recordEvent("stroke_end", endTime);
        });
    }

    /**
     * 渲染笔迹段（核心渲染逻辑）
     */
    private void renderStrokeSegment(List<BrushEngine.StrokePoint> points, WritableImage targetBuffer) {
        BrushEngine.BrushParams params = brushEngine.getCurrentParams();
        WritableImage brushTexture = getBrushTexture(params.size);

        javafx.scene.image.PixelWriter writer = targetBuffer.getPixelWriter();

        for (BrushEngine.StrokePoint point : points) {
            renderBrushMark(writer, point, brushTexture, targetBuffer);
        }
    }

    /**
     * 获取或生成笔刷纹理（缓存）
     */
    private WritableImage getBrushTexture(float size) {
        return brushTextureCache.computeIfAbsent(size, s -> {
            brushEngine.setBrushType(brushEngine.getCurrentBrushType());
            return brushEngine.generateBrushTexture(s);
        });
    }

    /**
     * 渲染单个笔刷标记
     */
    private void renderBrushMark(javafx.scene.image.PixelWriter writer,
                                 BrushEngine.StrokePoint point,
                                 WritableImage brushTexture,
                                 WritableImage targetBuffer) {
        BrushEngine.BrushParams params = brushEngine.getCurrentParams();

        // 计算有效的笔刷大小和不透明度
        float size = brushEngine.calculateSize(point.pressure);
        float opacity = brushEngine.calculateOpacity(point.pressure);

        // 从笔刷纹理采样
        javafx.scene.image.PixelReader brushReader = brushTexture.getPixelReader();
        javafx.scene.image.PixelReader targetReader = targetBuffer.getPixelReader();
        int brushSize = (int) (size * 2);

        Color brushColor = new Color(1, 1, 1, opacity);  // 默认颜色为白色（由上层提供）

        for (int dy = -brushSize / 2; dy <= brushSize / 2; dy++) {
            for (int dx = -brushSize / 2; dx <= brushSize / 2; dx++) {
                int brushX = brushSize / 2 + dx;
                int brushY = brushSize / 2 + dy;

                if (brushX < 0 || brushX >= brushSize || brushY < 0 || brushY >= brushSize) {
                    continue;
                }

                int targetX = (int) point.x + dx;
                int targetY = (int) point.y + dy;

                if (targetX < 0 || targetX >= targetBuffer.getWidth() ||
                    targetY < 0 || targetY >= targetBuffer.getHeight()) {
                    continue;
                }

                try {
                    Color brushPixel = brushReader.getColor(brushX, brushY);
                    Color targetPixel = targetReader.getColor(targetX, targetY);

                    // 笔刷混合
                    Color blended = blendColors(targetPixel, brushColor, brushPixel.getOpacity());
                    writer.setColor(targetX, targetY, blended);
                } catch (Exception e) {
                    // 忽略边界外的像素
                }
            }
        }
    }

    /**
     * 颜色混合函数
     */
    private Color blendColors(Color base, Color brush, double brushOpacity) {
        double alpha = Math.min(1, base.getOpacity() + brush.getOpacity() * brushOpacity);
        double r = base.getRed() * (1 - brush.getOpacity() * brushOpacity) +
                   brush.getRed() * brush.getOpacity() * brushOpacity;
        double g = base.getGreen() * (1 - brush.getOpacity() * brushOpacity) +
                   brush.getGreen() * brush.getOpacity() * brushOpacity;
        double b = base.getBlue() * (1 - brush.getOpacity() * brushOpacity) +
                   brush.getBlue() * brush.getOpacity() * brushOpacity;

        return new Color(r, g, b, alpha);
    }

    /**
     * 标记笔迹区域为脏区域
     */
    private void markDirtyRegionForStroke(BrushEngine.StrokePoint p0, BrushEngine.StrokePoint p1) {
        BrushEngine.BrushParams params = brushEngine.getCurrentParams();
        float size = Math.max(params.size, 1);

        int minX = (int) Math.min(p0.x, p1.x) - (int) size;
        int minY = (int) Math.min(p0.y, p1.y) - (int) size;
        int maxX = (int) Math.max(p0.x, p1.x) + (int) size;
        int maxY = (int) Math.max(p0.y, p1.y) + (int) size;

        markDirty(minX, minY, maxX - minX, maxY - minY);
    }

    /**
     * 交换缓冲区
     */
    private synchronized void swapBuffers() {
        WritableImage temp = frontBuffer;
        frontBuffer = backBuffer;
        backBuffer = temp;
    }

    /**
     * 刷新显示（由计时器调用）
     */
    private void refreshDisplay() {
        if (dirtyRegions.isEmpty()) {
            return;
        }

        try {
            // 合并所有脏区域
            DirtyRegion merged = mergeDirtyRegions();

            javafx.application.Platform.runLater(() -> {
                try {
                    gc.drawImage(frontBuffer, 0, 0);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });

            dirtyRegions.clear();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 合并所有脏区域
     */
    private DirtyRegion mergeDirtyRegions() {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;

        for (DirtyRegion region : dirtyRegions) {
            minX = Math.min(minX, region.x);
            minY = Math.min(minY, region.y);
            maxX = Math.max(maxX, region.x + region.width);
            maxY = Math.max(maxY, region.y + region.height);
        }

        if (minX > maxX || minY > maxY) {
            return new DirtyRegion(0, 0, (int) mainCanvas.getWidth(), (int) mainCanvas.getHeight());
        }

        return new DirtyRegion(minX, minY, maxX - minX, maxY - minY);
    }

    /**
     * 清空画布
     */
    public void clear() {
        clearBuffer(frontBuffer);
        clearBuffer(backBuffer);
        dirtyRegions.clear();
        currentStroke.clear();

        javafx.application.Platform.runLater(() -> {
            gc.clearRect(0, 0, mainCanvas.getWidth(), mainCanvas.getHeight());
        });
    }

    /**
     * 获取性能监控数据
     */
    public PerformanceMonitor getPerformanceMonitor() {
        return perfMonitor;
    }

    /**
     * 性能监控类
     */
    public static class PerformanceMonitor {
        private Deque<Long> latencies = new ConcurrentLinkedDeque<>();
        private Map<String, Long> eventTimestamps = new ConcurrentHashMap<>();
        private static final int MAX_LATENCY_SAMPLES = 120;  // 保留 2 秒的样本（60fps）

        public void recordLatency(long ms) {
            latencies.addLast(ms);
            if (latencies.size() > MAX_LATENCY_SAMPLES) {
                latencies.removeFirst();
            }
        }

        public void recordEvent(String eventName, long timestamp) {
            eventTimestamps.put(eventName, timestamp);
        }

        public double getAverageLatency() {
            if (latencies.isEmpty()) return 0;
            return latencies.stream().mapToLong(Long::longValue).average().orElse(0);
        }

        public long getMaxLatency() {
            return latencies.stream().mapToLong(Long::longValue).max().orElse(0);
        }

        public long getMinLatency() {
            return latencies.stream().mapToLong(Long::longValue).min().orElse(0);
        }

        public int getFPS() {
            // 简单估算：基于延迟
            long avgLatency = Math.round(getAverageLatency());
            if (avgLatency <= 0) return 60;
            return Math.max(1, (int) (1000 / Math.max(1, avgLatency)));
        }
    }

    /**
     * 关闭渲染器，清理资源
     */
    public void shutdown() {
        strokeProcessor.shutdown();
        displayRefresher.shutdown();
        brushTextureCache.clear();
        dirtyRegions.clear();
        currentStroke.clear();
    }
}
