package com.example.aicolorizer.engine;

import javafx.scene.image.WritableImage;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.PixelReader;
import javafx.scene.paint.Color;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * 图层管理系统（Layer Management System）
 *
 * 功能：
 * - 无限图层支持
 * - 图层混合模式
 * - 图层属性管理
 * - 分层存储策略
 *
 * @author AI Colorizer Pro
 * @version 1.0
 */
public class LayerManager {

    private static LayerManager instance;

    /**
     * 图层混合模式枚举
     */
    public enum BlendMode {
        NORMAL("正常", 0),
        MULTIPLY("正片叠底", 1),
        SCREEN("屏幕", 2),
        OVERLAY("叠加", 3),
        SOFT_LIGHT("柔光", 4),
        HARD_LIGHT("强光", 5),
        COLOR_DODGE("颜色减淡", 6),
        COLOR_BURN("颜色加深", 7),
        DARKEN("变暗", 8),
        LIGHTEN("变亮", 9);

        public final String displayName;
        public final int id;

        BlendMode(String displayName, int id) {
            this.displayName = displayName;
            this.id = id;
        }
    }

    /**
     * 图层数据类
     */
    public static class Layer {
        public String name;
        public int id;
        public WritableImage content;      // 图层内容
        public float opacity;              // 透明度 (0-1)
        public boolean visible;            // 可见性
        public boolean locked;             // 锁定状态
        public BlendMode blendMode;        // 混合模式
        public long createdTime;           // 创建时间
        public long modifiedTime;          // 修改时间

        // 虚拟内存相关
        private byte[] compressedData;     // 压缩后的数据
        private boolean isInMemory;        // 是否在内存中

        public Layer(String name, int width, int height) {
            this.name = name;
            this.id = UUID.randomUUID().hashCode();
            this.content = new WritableImage(width, height);
            this.opacity = 1.0f;
            this.visible = true;
            this.locked = false;
            this.blendMode = BlendMode.NORMAL;
            this.createdTime = System.currentTimeMillis();
            this.modifiedTime = System.currentTimeMillis();
            this.isInMemory = true;
        }

        public void updateModifiedTime() {
            this.modifiedTime = System.currentTimeMillis();
        }

        /**
         * 克隆图层
         */
        public Layer clone() {
            Layer copy = new Layer(this.name + " Copy", (int) this.content.getWidth(), (int) this.content.getHeight());
            copy.opacity = this.opacity;
            copy.visible = this.visible;
            copy.locked = this.locked;
            copy.blendMode = this.blendMode;

            // 复制图像内容
            PixelReader reader = this.content.getPixelReader();
            PixelWriter writer = copy.content.getPixelWriter();
            for (int y = 0; y < this.content.getHeight(); y++) {
                for (int x = 0; x < this.content.getWidth(); x++) {
                    writer.setColor(x, y, reader.getColor(x, y));
                }
            }

            return copy;
        }
    }

    /**
     * 图层历史记录（用于撤销/重做）
     */
    public static class LayerSnapshot {
        public List<Layer> layers;
        public Layer activeLayer;
        public long timestamp;

        public LayerSnapshot(List<Layer> layers, Layer activeLayer) {
            this.layers = new ArrayList<>(layers);
            this.activeLayer = activeLayer;
            this.timestamp = System.currentTimeMillis();
        }
    }

    // 图层列表
    private List<Layer> layers = Collections.synchronizedList(new ArrayList<>());

    // 当前活跃图层
    private Layer activeLayer;

    // 画布尺寸
    private int canvasWidth;
    private int canvasHeight;

    // 历史记录（撤销/重做）
    private Deque<LayerSnapshot> history = new ConcurrentLinkedDeque<>();
    private Deque<LayerSnapshot> redoHistory = new ConcurrentLinkedDeque<>();
    private static final int MAX_HISTORY = 50;

    // 图层观察者
    private List<LayerChangeListener> listeners = Collections.synchronizedList(new ArrayList<>());

    private LayerManager(int width, int height) {
        this.canvasWidth = width;
        this.canvasHeight = height;

        // 创建背景图层
        Layer backgroundLayer = new Layer("背景", width, height);
        backgroundLayer.locked = false;
        layers.add(backgroundLayer);
        activeLayer = backgroundLayer;

        // 保存初始状态
        saveSnapshot();
    }

    /**
     * 获取单例实例
     */
    public static synchronized LayerManager getInstance(int width, int height) {
        if (instance == null) {
            instance = new LayerManager(width, height);
        }
        return instance;
    }

    /**
     * 获取现有实例
     */
    public static synchronized LayerManager getInstance() {
        return instance;
    }

    /**
     * 新建图层
     */
    public Layer createLayer(String name) {
        Layer newLayer = new Layer(name, canvasWidth, canvasHeight);
        layers.add(0, newLayer);  // 添加到最上层
        activeLayer = newLayer;
        notifyLayersChanged();
        return newLayer;
    }

    /**
     * 删除图层
     */
    public void deleteLayer(Layer layer) {
        if (layers.size() <= 1) {
            return;  // 至少保留一个图层
        }
        layers.remove(layer);
        if (activeLayer == layer) {
            activeLayer = layers.get(0);
        }
        notifyLayersChanged();
    }

    /**
     * 设置活跃图层
     */
    public void setActiveLayer(Layer layer) {
        if (layers.contains(layer)) {
            activeLayer = layer;
            notifyActiveLayerChanged();
        }
    }

    /**
     * 获取活跃图层
     */
    public Layer getActiveLayer() {
        return activeLayer;
    }

    /**
     * 获取所有图层
     */
    public List<Layer> getLayers() {
        return new ArrayList<>(layers);
    }

    /**
     * 移动图层位置
     */
    public void moveLayer(Layer layer, int newIndex) {
        if (!layers.contains(layer)) return;
        layers.remove(layer);
        newIndex = Math.max(0, Math.min(newIndex, layers.size()));
        layers.add(newIndex, layer);
        notifyLayersChanged();
    }

    /**
     * 图层上移
     */
    public void raiseLayer(Layer layer) {
        int idx = layers.indexOf(layer);
        if (idx > 0) {
            moveLayer(layer, idx - 1);
        }
    }

    /**
     * 图层下移
     */
    public void lowerLayer(Layer layer) {
        int idx = layers.indexOf(layer);
        if (idx >= 0 && idx < layers.size() - 1) {
            moveLayer(layer, idx + 1);
        }
    }

    /**
     * 合并图层（向下）
     */
    public void mergeLayerDown(Layer layer) {
        int idx = layers.indexOf(layer);
        if (idx <= 0 || idx >= layers.size()) return;

        Layer belowLayer = layers.get(idx + 1);
        mergeLayersInternal(layer, belowLayer);
        deleteLayer(layer);
    }

    /**
     * 合并所有图层
     */
    public void mergeAllLayers() {
        if (layers.size() <= 1) return;

        Layer baseLayer = layers.get(layers.size() - 1);

        while (layers.size() > 1) {
            Layer topLayer = layers.get(0);
            mergeLayersInternal(topLayer, baseLayer);
            deleteLayer(topLayer);
        }
    }

    /**
     * 内部合并逻辑
     */
    private void mergeLayersInternal(Layer topLayer, Layer bottomLayer) {
        PixelReader topReader = topLayer.content.getPixelReader();
        PixelWriter bottomWriter = bottomLayer.content.getPixelWriter();
        PixelReader bottomReader = bottomLayer.content.getPixelReader();

        for (int y = 0; y < canvasHeight; y++) {
            for (int x = 0; x < canvasWidth; x++) {
                Color topColor = topReader.getColor(x, y);
                Color bottomColor = bottomReader.getColor(x, y);

                // 应用混合模式和不透明度
                Color blended = blendColors(bottomColor, topColor, topLayer.opacity, topLayer.blendMode);
                bottomWriter.setColor(x, y, blended);
            }
        }
    }

    /**
     * 根据混合模式混合颜色
     */
    private Color blendColors(Color bottom, Color top, float opacity, BlendMode mode) {
        if (mode == BlendMode.NORMAL) {
            return normalBlend(bottom, top, opacity);
        } else if (mode == BlendMode.MULTIPLY) {
            return multiplyBlend(bottom, top, opacity);
        } else if (mode == BlendMode.SCREEN) {
            return screenBlend(bottom, top, opacity);
        } else if (mode == BlendMode.OVERLAY) {
            return overlayBlend(bottom, top, opacity);
        } else if (mode == BlendMode.SOFT_LIGHT) {
            return softLightBlend(bottom, top, opacity);
        } else if (mode == BlendMode.HARD_LIGHT) {
            return hardLightBlend(bottom, top, opacity);
        } else if (mode == BlendMode.COLOR_DODGE) {
            return colorDodgeBlend(bottom, top, opacity);
        } else if (mode == BlendMode.COLOR_BURN) {
            return colorBurnBlend(bottom, top, opacity);
        } else if (mode == BlendMode.DARKEN) {
            return darkenBlend(bottom, top, opacity);
        } else if (mode == BlendMode.LIGHTEN) {
            return lightenBlend(bottom, top, opacity);
        }
        return normalBlend(bottom, top, opacity);
    }

    // 混合模式实现
    private Color normalBlend(Color bottom, Color top, float opacity) {
        double alpha = Math.min(1, bottom.getOpacity() + top.getOpacity() * opacity);
        double r = bottom.getRed() * (1 - top.getOpacity() * opacity) + top.getRed() * top.getOpacity() * opacity;
        double g = bottom.getGreen() * (1 - top.getOpacity() * opacity) + top.getGreen() * top.getOpacity() * opacity;
        double b = bottom.getBlue() * (1 - top.getOpacity() * opacity) + top.getBlue() * top.getOpacity() * opacity;
        return new Color(r, g, b, alpha);
    }

    private Color multiplyBlend(Color bottom, Color top, float opacity) {
        double r = bottom.getRed() * top.getRed();
        double g = bottom.getGreen() * top.getGreen();
        double b = bottom.getBlue() * top.getBlue();
        return new Color(r, g, b, bottom.getOpacity());
    }

    private Color screenBlend(Color bottom, Color top, float opacity) {
        double r = 1 - (1 - bottom.getRed()) * (1 - top.getRed());
        double g = 1 - (1 - bottom.getGreen()) * (1 - top.getGreen());
        double b = 1 - (1 - bottom.getBlue()) * (1 - top.getBlue());
        return new Color(r, g, b, bottom.getOpacity());
    }

    private Color overlayBlend(Color bottom, Color top, float opacity) {
        double r = bottom.getRed() < 0.5 ?
            2 * bottom.getRed() * top.getRed() :
            1 - 2 * (1 - bottom.getRed()) * (1 - top.getRed());
        double g = bottom.getGreen() < 0.5 ?
            2 * bottom.getGreen() * top.getGreen() :
            1 - 2 * (1 - bottom.getGreen()) * (1 - top.getGreen());
        double b = bottom.getBlue() < 0.5 ?
            2 * bottom.getBlue() * top.getBlue() :
            1 - 2 * (1 - bottom.getBlue()) * (1 - top.getBlue());
        return new Color(r, g, b, bottom.getOpacity());
    }

    private Color softLightBlend(Color bottom, Color top, float opacity) {
        double r = softLightChannel(bottom.getRed(), top.getRed());
        double g = softLightChannel(bottom.getGreen(), top.getGreen());
        double b = softLightChannel(bottom.getBlue(), top.getBlue());
        return new Color(r, g, b, bottom.getOpacity());
    }

    private double softLightChannel(double base, double top) {
        return top < 0.5 ?
            2 * base * top + base * base * (1 - 2 * top) :
            2 * base * (1 - top) + Math.sqrt(base) * (2 * top - 1);
    }

    private Color hardLightBlend(Color bottom, Color top, float opacity) {
        double r = top.getRed() < 0.5 ?
            2 * bottom.getRed() * top.getRed() :
            1 - 2 * (1 - bottom.getRed()) * (1 - top.getRed());
        double g = top.getGreen() < 0.5 ?
            2 * bottom.getGreen() * top.getGreen() :
            1 - 2 * (1 - bottom.getGreen()) * (1 - top.getGreen());
        double b = top.getBlue() < 0.5 ?
            2 * bottom.getBlue() * top.getBlue() :
            1 - 2 * (1 - bottom.getBlue()) * (1 - top.getBlue());
        return new Color(r, g, b, bottom.getOpacity());
    }

    private Color colorDodgeBlend(Color bottom, Color top, float opacity) {
        double r = top.getRed() == 1.0 ? 1.0 : Math.min(1.0, bottom.getRed() / (1 - top.getRed()));
        double g = top.getGreen() == 1.0 ? 1.0 : Math.min(1.0, bottom.getGreen() / (1 - top.getGreen()));
        double b = top.getBlue() == 1.0 ? 1.0 : Math.min(1.0, bottom.getBlue() / (1 - top.getBlue()));
        return new Color(r, g, b, bottom.getOpacity());
    }

    private Color colorBurnBlend(Color bottom, Color top, float opacity) {
        double r = top.getRed() == 0.0 ? 0.0 : 1.0 - Math.min(1.0, (1 - bottom.getRed()) / top.getRed());
        double g = top.getGreen() == 0.0 ? 0.0 : 1.0 - Math.min(1.0, (1 - bottom.getGreen()) / top.getGreen());
        double b = top.getBlue() == 0.0 ? 0.0 : 1.0 - Math.min(1.0, (1 - bottom.getBlue()) / top.getBlue());
        return new Color(r, g, b, bottom.getOpacity());
    }

    private Color darkenBlend(Color bottom, Color top, float opacity) {
        double r = Math.min(bottom.getRed(), top.getRed());
        double g = Math.min(bottom.getGreen(), top.getGreen());
        double b = Math.min(bottom.getBlue(), top.getBlue());
        return new Color(r, g, b, bottom.getOpacity());
    }

    private Color lightenBlend(Color bottom, Color top, float opacity) {
        double r = Math.max(bottom.getRed(), top.getRed());
        double g = Math.max(bottom.getGreen(), top.getGreen());
        double b = Math.max(bottom.getBlue(), top.getBlue());
        return new Color(r, g, b, bottom.getOpacity());
    }

    /**
     * 组合所有图层到单个图像
     */
    public WritableImage composeLayers() {
        WritableImage result = new WritableImage(canvasWidth, canvasHeight);
        PixelWriter writer = result.getPixelWriter();
        PixelReader resultReader = result.getPixelReader();

        // 初始化为白色
        for (int y = 0; y < canvasHeight; y++) {
            for (int x = 0; x < canvasWidth; x++) {
                writer.setColor(x, y, Color.WHITE);
            }
        }

        // 从下往上合并图层
        for (int i = layers.size() - 1; i >= 0; i--) {
            Layer layer = layers.get(i);
            if (!layer.visible) continue;

            PixelReader layerReader = layer.content.getPixelReader();
            for (int y = 0; y < canvasHeight; y++) {
                for (int x = 0; x < canvasWidth; x++) {
                    Color layerColor = layerReader.getColor(x, y);
                    Color baseColor = resultReader.getColor(x, y);

                    Color blended = blendColors(baseColor, layerColor, layer.opacity, layer.blendMode);
                    writer.setColor(x, y, blended);
                }
            }
        }

        return result;
    }

    /**
     * 保存快照（用于撤销）
     */
    public void saveSnapshot() {
        List<Layer> layerCopy = new ArrayList<>();
        for (Layer layer : layers) {
            layerCopy.add(layer.clone());
        }
        history.addLast(new LayerSnapshot(layerCopy, activeLayer));
        redoHistory.clear();

        if (history.size() > MAX_HISTORY) {
            history.removeFirst();
        }
    }

    /**
     * 撤销
     */
    public void undo() {
        if (history.size() <= 1) return;

        LayerSnapshot current = history.removeLast();
        redoHistory.addLast(current);

        LayerSnapshot previous = history.peekLast();
        if (previous != null) {
            layers.clear();
            layers.addAll(previous.layers);
            activeLayer = previous.activeLayer;
            notifyLayersChanged();
        }
    }

    /**
     * 重做
     */
    public void redo() {
        if (redoHistory.isEmpty()) return;

        LayerSnapshot snapshot = redoHistory.removeLast();
        history.addLast(snapshot);
        layers.clear();
        layers.addAll(snapshot.layers);
        activeLayer = snapshot.activeLayer;
        notifyLayersChanged();
    }

    /**
     * 图层变化监听器
     */
    public interface LayerChangeListener {
        void onLayersChanged();
        void onActiveLayerChanged();
    }

    /**
     * 添加监听器
     */
    public void addListener(LayerChangeListener listener) {
        listeners.add(listener);
    }

    /**
     * 移除监听器
     */
    public void removeListener(LayerChangeListener listener) {
        listeners.remove(listener);
    }

    /**
     * 通知图层变化
     */
    private void notifyLayersChanged() {
        for (LayerChangeListener listener : listeners) {
            listener.onLayersChanged();
        }
    }

    /**
     * 通知活跃图层变化
     */
    private void notifyActiveLayerChanged() {
        for (LayerChangeListener listener : listeners) {
            listener.onActiveLayerChanged();
        }
    }
}
