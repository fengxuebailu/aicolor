package com.example.aicolorizer.engine;

import javafx.scene.input.TouchEvent;
import javafx.scene.input.TouchPoint;
import java.util.*;
import java.util.concurrent.*;

/**
 * 手势识别系统（Gesture Recognition System）
 *
 * 功能：
 * - 双指、三指、四指手势识别
 * - 长按、拖拽等基础手势
 * - 手势冲突检测与优先级
 * - 完整的手势回调系统
 *
 * @author AI Colorizer Pro
 * @version 1.0
 */
public class GestureRecognizer {

    private static GestureRecognizer instance;

    /**
     * 手势类型枚举
     */
    public enum GestureType {
        SINGLE_DRAW("单指绘画"),
        SINGLE_DRAG("单指拖拽"),
        SINGLE_TAP("单指轻击"),
        DOUBLE_TAP("双指轻击"),
        DOUBLE_PINCH("双指开合"),
        DOUBLE_ROTATE("双指旋转"),
        TRIPLE_TAP("三指轻击"),
        TRIPLE_SWIPE_UP("三指向上滑动"),
        TRIPLE_SWIPE_DOWN("三指向下滑动"),
        QUAD_TAP("四指轻击"),
        LONG_PRESS("长按"),
        NONE("未识别手势");

        public final String displayName;

        GestureType(String displayName) {
            this.displayName = displayName;
        }
    }

    /**
     * 手势事件数据
     */
    public static class GestureEvent {
        public GestureType type;
        public double startX, startY;       // 手势起始点
        public double currentX, currentY;   // 当前点
        public double scale = 1.0;          // 缩放比例（用于 Pinch）
        public double rotation = 0.0;       // 旋转角度（用于 Rotate）
        public long duration = 0;           // 手势持续时间（ms）
        public int touchCount = 0;          // 触点数

        public GestureEvent(GestureType type) {
            this.type = type;
        }

        @Override
        public String toString() {
            return String.format("[%s] at (%.1f, %.1f), duration: %dms",
                type.displayName, startX, startY, duration);
        }
    }

    /**
     * 手势监听器接口
     */
    public interface GestureListener {
        void onGestureRecognized(GestureEvent event);
    }

    // 手势监听器列表
    private List<GestureListener> listeners = Collections.synchronizedList(new ArrayList<>());

    // 触点跟踪
    private class TouchTracker {
        public int id;
        public double startX, startY;
        public double currentX, currentY;
        public long startTime;
        public long lastUpdateTime;
        public boolean isActive;

        public TouchTracker(int id, double x, double y) {
            this.id = id;
            this.startX = x;
            this.startY = y;
            this.currentX = x;
            this.currentY = y;
            this.startTime = System.currentTimeMillis();
            this.lastUpdateTime = startTime;
            this.isActive = true;
        }

        public void update(double x, double y) {
            this.currentX = x;
            this.currentY = y;
            this.lastUpdateTime = System.currentTimeMillis();
        }

        public double getDistance() {
            double dx = currentX - startX;
            double dy = currentY - startY;
            return Math.sqrt(dx * dx + dy * dy);
        }

        public long getDuration() {
            return System.currentTimeMillis() - startTime;
        }
    }

    private Map<Integer, TouchTracker> trackers = Collections.synchronizedMap(new HashMap<>());

    // 长按定时器
    private ScheduledExecutorService longPressExecutor = Executors.newScheduledThreadPool(1, r -> {
        Thread t = new Thread(r);
        t.setName("LongPressDetector");
        t.setDaemon(true);
        return t;
    });

    // 长按任务
    private Map<Integer, ScheduledFuture<?>> longPressTasks = new ConcurrentHashMap<>();

    // 手势参数
    private static final long LONG_PRESS_DURATION = 1000;  // 1 秒
    private static final int TAP_MAX_DISTANCE = 20;         // px
    private static final long TAP_MAX_DURATION = 300;       // ms
    private static final double PINCH_MIN_CHANGE = 0.15;    // 最小缩放变化
    private static final double ROTATE_MIN_ANGLE = 10;      // 最小旋转角度

    // 最后识别的手势
    private GestureType lastGestureType = GestureType.NONE;
    private long lastGestureTime = 0;

    private GestureRecognizer() {
    }

    /**
     * 获取单例实例
     */
    public static synchronized GestureRecognizer getInstance() {
        if (instance == null) {
            instance = new GestureRecognizer();
        }
        return instance;
    }

    /**
     * 处理触摸事件开始
     */
    public void onTouchPressed(TouchEvent event) {
        for (TouchPoint point : event.getTouchPoints()) {
            int pointId = point.getId();
            TouchTracker tracker = new TouchTracker(
                pointId,
                point.getSceneX(),
                point.getSceneY()
            );
            trackers.put(pointId, tracker);

            // 为每个触点启动长按检测
            startLongPressDetection(pointId, point);
        }

        // 检测初始手势类型
        if (event.getTouchPoints().size() >= 2) {
            checkMultiTouchGesture(event);
        }
    }

    /**
     * 处理触摸事件移动
     */
    public void onTouchMoved(TouchEvent event) {
        List<TouchPoint> points = event.getTouchPoints();

        // 更新所有跟踪点
        for (TouchPoint point : points) {
            TouchTracker tracker = trackers.get(point.getId());
            if (tracker != null) {
                tracker.update(point.getSceneX(), point.getSceneY());

                // 如果移动距离过大，取消长按
                if (tracker.getDistance() > TAP_MAX_DISTANCE) {
                    cancelLongPress(point.getId());
                }
            }
        }

        // 根据触点数识别手势
        if (points.size() == 1) {
            checkSingleTouchGesture(event);
        } else if (points.size() == 2) {
            checkDoubleTouchGesture(event);
        } else if (points.size() == 3) {
            checkTripleTouchGesture(event);
        } else if (points.size() >= 4) {
            checkQuadTouchGesture(event);
        }
    }

    /**
     * 处理触摸事件结束
     */
    public void onTouchReleased(TouchEvent event) {
        for (TouchPoint point : event.getTouchPoints()) {
            int pointId = point.getId();
            TouchTracker tracker = trackers.get(pointId);

            if (tracker != null) {
                tracker.isActive = false;

                // 取消长按检测
                cancelLongPress(pointId);

                // 检测轻击手势
                if (tracker.getDistance() < TAP_MAX_DISTANCE &&
                    tracker.getDuration() < TAP_MAX_DURATION) {
                    checkTapGesture(event, pointId);
                }
            }

            // 移除跟踪器
            trackers.remove(pointId);
        }
    }

    /**
     * 单指手势识别
     */
    private void checkSingleTouchGesture(TouchEvent event) {
        if (event.getTouchPoints().isEmpty()) return;

        TouchPoint point = event.getTouchPoints().get(0);
        TouchTracker tracker = trackers.get(point.getId());

        if (tracker == null) return;

        // 判断是绘画还是拖拽
        double distance = tracker.getDistance();

        GestureEvent gestureEvent = new GestureEvent(
            distance < TAP_MAX_DISTANCE ? GestureType.SINGLE_DRAW : GestureType.SINGLE_DRAG
        );
        gestureEvent.startX = tracker.startX;
        gestureEvent.startY = tracker.startY;
        gestureEvent.currentX = point.getSceneX();
        gestureEvent.currentY = point.getSceneY();
        gestureEvent.duration = tracker.getDuration();
        gestureEvent.touchCount = 1;

        notifyGestureRecognized(gestureEvent);
    }

    /**
     * 双指手势识别
     */
    private void checkDoubleTouchGesture(TouchEvent event) {
        List<TouchPoint> points = event.getTouchPoints();
        if (points.size() != 2) return;

        TouchTracker t1 = trackers.get(points.get(0).getId());
        TouchTracker t2 = trackers.get(points.get(1).getId());

        if (t1 == null || t2 == null) return;

        // 计算两点之间的距离和角度
        double currentDist = distance(
            points.get(0).getSceneX(), points.get(0).getSceneY(),
            points.get(1).getSceneX(), points.get(1).getSceneY()
        );

        double startDist = distance(t1.startX, t1.startY, t2.startX, t2.startY);
        double scale = currentDist / startDist;

        double currentAngle = angle(
            points.get(0).getSceneX(), points.get(0).getSceneY(),
            points.get(1).getSceneX(), points.get(1).getSceneY()
        );

        double startAngle = angle(t1.startX, t1.startY, t2.startX, t2.startY);
        double rotation = currentAngle - startAngle;

        // 判断是缩放还是旋转
        boolean isPinch = Math.abs(scale - 1.0) > PINCH_MIN_CHANGE;
        boolean isRotate = Math.abs(rotation) > ROTATE_MIN_ANGLE;

        GestureType type = GestureType.NONE;
        if (isPinch && !isRotate) {
            type = GestureType.DOUBLE_PINCH;
        } else if (isRotate && !isPinch) {
            type = GestureType.DOUBLE_ROTATE;
        } else if (isPinch && isRotate) {
            // 同时缩放和旋转，优先识别缩放
            type = GestureType.DOUBLE_PINCH;
        }

        if (type != GestureType.NONE) {
            GestureEvent gestureEvent = new GestureEvent(type);
            gestureEvent.startX = (t1.startX + t2.startX) / 2;
            gestureEvent.startY = (t1.startY + t2.startY) / 2;
            gestureEvent.currentX = (points.get(0).getSceneX() + points.get(1).getSceneX()) / 2;
            gestureEvent.currentY = (points.get(0).getSceneY() + points.get(1).getSceneY()) / 2;
            gestureEvent.scale = scale;
            gestureEvent.rotation = rotation;
            gestureEvent.duration = Math.max(t1.getDuration(), t2.getDuration());
            gestureEvent.touchCount = 2;

            notifyGestureRecognized(gestureEvent);
        }
    }

    /**
     * 三指手势识别
     */
    private void checkTripleTouchGesture(TouchEvent event) {
        List<TouchPoint> points = event.getTouchPoints();
        if (points.size() != 3) return;

        // 三指垂直滑动检测
        double minX = Double.MAX_VALUE, maxX = Double.MIN_VALUE;
        double minY = Double.MAX_VALUE, maxY = Double.MIN_VALUE;

        for (TouchPoint point : points) {
            minX = Math.min(minX, point.getSceneX());
            maxX = Math.max(maxX, point.getSceneX());
            minY = Math.min(minY, point.getSceneY());
            maxY = Math.max(maxY, point.getSceneY());
        }

        double verticalMove = maxY - minY;
        double horizontalMove = maxX - minX;

        // 垂直滑动 > 水平滑动
        if (Math.abs(verticalMove) > Math.abs(horizontalMove) && verticalMove > 30) {
            GestureType type = verticalMove > 0 ?
                GestureType.TRIPLE_SWIPE_DOWN :
                GestureType.TRIPLE_SWIPE_UP;

            GestureEvent gestureEvent = new GestureEvent(type);
            gestureEvent.startX = (minX + maxX) / 2;
            gestureEvent.startY = (minY + maxY) / 2;
            gestureEvent.touchCount = 3;

            notifyGestureRecognized(gestureEvent);
        }
    }

    /**
     * 四指手势识别
     */
    private void checkQuadTouchGesture(TouchEvent event) {
        List<TouchPoint> points = event.getTouchPoints();
        if (points.size() < 4) return;

        // 四指轻击
        boolean allStationary = true;
        for (TouchPoint point : points) {
            TouchTracker tracker = trackers.get(point.getId());
            if (tracker != null && tracker.getDistance() > TAP_MAX_DISTANCE) {
                allStationary = false;
                break;
            }
        }

        if (allStationary) {
            GestureEvent gestureEvent = new GestureEvent(GestureType.QUAD_TAP);
            gestureEvent.touchCount = 4;
            notifyGestureRecognized(gestureEvent);
        }
    }

    /**
     * 多点触碰初始手势
     */
    private void checkMultiTouchGesture(TouchEvent event) {
        // 初始化时可以进行一些检测
        // 例如检查是否是有意的多点触控
    }

    /**
     * 轻击手势识别
     */
    private void checkTapGesture(TouchEvent event, int pointId) {
        TouchPoint point = event.getTouchPoints().stream()
            .filter(p -> p.getId() == pointId)
            .findFirst()
            .orElse(null);

        if (point == null) return;

        int totalPoints = event.getTouchPoints().size();

        GestureType type = switch (totalPoints) {
            case 1 -> GestureType.SINGLE_TAP;
            case 2 -> GestureType.DOUBLE_TAP;
            case 3 -> GestureType.TRIPLE_TAP;
            default -> GestureType.QUAD_TAP;
        };

        GestureEvent gestureEvent = new GestureEvent(type);
        gestureEvent.startX = point.getSceneX();
        gestureEvent.startY = point.getSceneY();
        gestureEvent.currentX = point.getSceneX();
        gestureEvent.currentY = point.getSceneY();
        gestureEvent.touchCount = totalPoints;

        notifyGestureRecognized(gestureEvent);
    }

    /**
     * 启动长按检测
     */
    private void startLongPressDetection(int pointId, TouchPoint point) {
        ScheduledFuture<?> task = longPressExecutor.schedule(() -> {
            if (trackers.containsKey(pointId)) {
                TouchTracker tracker = trackers.get(pointId);
                if (tracker.isActive && tracker.getDistance() < TAP_MAX_DISTANCE) {
                    GestureEvent gestureEvent = new GestureEvent(GestureType.LONG_PRESS);
                    gestureEvent.startX = tracker.startX;
                    gestureEvent.startY = tracker.startY;
                    gestureEvent.currentX = tracker.currentX;
                    gestureEvent.currentY = tracker.currentY;
                    gestureEvent.duration = LONG_PRESS_DURATION;
                    gestureEvent.touchCount = trackers.size();

                    notifyGestureRecognized(gestureEvent);
                }
            }
        }, LONG_PRESS_DURATION, TimeUnit.MILLISECONDS);

        longPressTasks.put(pointId, task);
    }

    /**
     * 取消长按检测
     */
    private void cancelLongPress(int pointId) {
        ScheduledFuture<?> task = longPressTasks.remove(pointId);
        if (task != null) {
            task.cancel(false);
        }
    }

    /**
     * 添加手势监听器
     */
    public void addGestureListener(GestureListener listener) {
        listeners.add(listener);
    }

    /**
     * 移除手势监听器
     */
    public void removeGestureListener(GestureListener listener) {
        listeners.remove(listener);
    }

    /**
     * 通知手势识别
     */
    private void notifyGestureRecognized(GestureEvent event) {
        lastGestureType = event.type;
        lastGestureTime = System.currentTimeMillis();

        for (GestureListener listener : listeners) {
            try {
                listener.onGestureRecognized(event);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 获取最后识别的手势
     */
    public GestureType getLastGestureType() {
        return lastGestureType;
    }

    /**
     * 计算两点之间的距离
     */
    private double distance(double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * 计算两点连线的角度（度）
     */
    private double angle(double x1, double y1, double x2, double y2) {
        return Math.toDegrees(Math.atan2(y2 - y1, x2 - x1));
    }

    /**
     * 清空所有识别器状态
     */
    public void reset() {
        trackers.clear();
        longPressTasks.values().forEach(task -> task.cancel(false));
        longPressTasks.clear();
        lastGestureType = GestureType.NONE;
    }

    /**
     * 关闭识别器
     */
    public void shutdown() {
        reset();
        longPressExecutor.shutdown();
    }
}
