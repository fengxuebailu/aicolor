package com.example.aicolorizer.model;

import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 上色项目模型 - 管理项目的所有图像和操作历史
 */
public class ColorizerProject {
    private File originalFile;
    private Image originalImage;
    private Image colorizedImage;
    private Image editedImage;  // 用户编辑后的图像
    private List<HistoryEntry> history;
    private int currentHistoryIndex = -1;
    private LocalDateTime createdTime;
    private LocalDateTime lastModifiedTime;

    public ColorizerProject() {
        this.history = new ArrayList<>();
        this.createdTime = LocalDateTime.now();
        this.lastModifiedTime = LocalDateTime.now();
    }

    public void setOriginalFile(File file) {
        this.originalFile = file;
        this.lastModifiedTime = LocalDateTime.now();
    }

    public void setOriginalImage(Image image) {
        this.originalImage = image;
        addHistoryEntry("加载原始图像", originalImage);
        this.lastModifiedTime = LocalDateTime.now();
    }

    public void setColorizedImage(Image image) {
        this.colorizedImage = image;
        this.editedImage = image;  // 初始编辑图像等于AI上色结果
        addHistoryEntry("AI上色完成", image);
        this.lastModifiedTime = LocalDateTime.now();
    }

    public void setEditedImage(Image image) {
        this.editedImage = image;
        addHistoryEntry("图像编辑", image);
        this.lastModifiedTime = LocalDateTime.now();
    }

    public File getOriginalFile() {
        return originalFile;
    }

    public Image getOriginalImage() {
        return originalImage;
    }

    public Image getColorizedImage() {
        return colorizedImage;
    }

    public Image getEditedImage() {
        return editedImage;
    }

    public List<HistoryEntry> getHistory() {
        return history;
    }

    public boolean canUndo() {
        return currentHistoryIndex > 0;
    }

    public boolean canRedo() {
        return currentHistoryIndex < history.size() - 1;
    }

    public void undo() {
        if (canUndo()) {
            currentHistoryIndex--;
            editedImage = history.get(currentHistoryIndex).getImage();
        }
    }

    public void redo() {
        if (canRedo()) {
            currentHistoryIndex++;
            editedImage = history.get(currentHistoryIndex).getImage();
        }
    }

    private void addHistoryEntry(String description, Image image) {
        // 删除当前索引后的所有历史（因为有新操作）
        while (history.size() > currentHistoryIndex + 1) {
            history.remove(history.size() - 1);
        }

        // 复制图像以保存快照
        WritableImage snapshot = new WritableImage(
            (int) image.getWidth(),
            (int) image.getHeight()
        );
        snapshot.getPixelWriter().setPixels(
            0, 0,
            (int) image.getWidth(),
            (int) image.getHeight(),
            image.getPixelReader(),
            0, 0
        );

        history.add(new HistoryEntry(description, snapshot, LocalDateTime.now()));
        currentHistoryIndex = history.size() - 1;
    }

    public void clearHistory() {
        history.clear();
        currentHistoryIndex = -1;
    }

    public static class HistoryEntry {
        private final String description;
        private final Image image;
        private final LocalDateTime timestamp;

        public HistoryEntry(String description, Image image, LocalDateTime timestamp) {
            this.description = description;
            this.image = image;
            this.timestamp = timestamp;
        }

        public String getDescription() {
            return description;
        }

        public Image getImage() {
            return image;
        }

        public LocalDateTime getTimestamp() {
            return timestamp;
        }
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public LocalDateTime getLastModifiedTime() {
        return lastModifiedTime;
    }
}
