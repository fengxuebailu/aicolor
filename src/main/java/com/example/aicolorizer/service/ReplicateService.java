package com.example.aicolorizer.service;

import com.example.aicolorizer.config.AppConfig;
import javafx.scene.image.Image;
import kong.unirest.HttpResponse;
import kong.unirest.Unirest;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.file.Files;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Replicate API 服务
 * 处理与 Replicate AI 模型的所有交互
 */
public class ReplicateService {
    private static final Logger logger = LoggerFactory.getLogger(ReplicateService.class);
    private static final String API_BASE_URL = "https://api.replicate.com/v1/";
    private static final String COLORIZATION_MODEL = "google/nano-banana";
    private static final int MAX_RETRIES = 3;
    private static final int POLL_INTERVAL_SECONDS = 2;
    private static final int MAX_WAIT_MINUTES = 30;

    private final AppConfig config;

    public ReplicateService() {
        this.config = AppConfig.getInstance();
    }

    /**
     * 异步上色图像
     * @param imageFile 输入的线稿图像文件
     * @param progressCallback 进度回调
     * @param resultCallback 结果回调（成功时）
     * @param errorCallback 错误回调
     */
    public void colorizeImageAsync(
            File imageFile,
            Consumer<String> progressCallback,
            Consumer<Image> resultCallback,
            Consumer<String> errorCallback) {

        new Thread(() -> {
            try {
                Image result = colorizeImage(imageFile, progressCallback);
                resultCallback.accept(result);
            } catch (Exception e) {
                logger.error("Colorization failed", e);
                errorCallback.accept("上色失败: " + e.getMessage());
            }
        }).start();
    }

    /**
     * 同步上色图像（在后台线程中使用）
     */
    private Image colorizeImage(File imageFile, Consumer<String> progressCallback) throws Exception {
        if (!config.isApiTokenConfigured()) {
            throw new RuntimeException("API Token未配置");
        }

        progressCallback.accept("步骤 1/3: 准备图片数据...");
        String dataUri = prepareImageDataUri(imageFile);

        progressCallback.accept("步骤 2/3: 请求AI模型开始上色...");
        String predictionUrl = createPrediction(dataUri);

        progressCallback.accept("步骤 3/3: AI正在工作... (请耐心等待)");
        return waitForPredictionResult(predictionUrl);
    }

    /**
     * 将图像文件转换为Data URI格式
     */
    private String prepareImageDataUri(File imageFile) throws Exception {
        byte[] fileBytes = Files.readAllBytes(imageFile.toPath());
        String base64String = Base64.getEncoder().encodeToString(fileBytes);
        String mimeType = Files.probeContentType(imageFile.toPath());
        if (mimeType == null) {
            mimeType = "application/octet-stream";
        }
        return "data:" + mimeType + ";base64," + base64String;
    }

    /**
     * 创建预测任务
     */
    private String createPrediction(String dataUri) throws Exception {
        JSONObject inputJson = new JSONObject();
        inputJson.put("prompt", "Colorize the line art, masterpiece, best quality, vibrant colors, anime style");

        JSONArray imageArray = new JSONArray();
        imageArray.put(dataUri);
        inputJson.put("image_input", imageArray);

        JSONObject rootJson = new JSONObject();
        rootJson.put("input", inputJson);

        String apiUrl = API_BASE_URL + "models/" + COLORIZATION_MODEL + "/predictions";

        HttpResponse<String> response = Unirest.post(apiUrl)
                .header("Authorization", "Token " + config.getReplicateApiToken())
                .header("Content-Type", "application/json")
                .body(rootJson.toString())
                .asString();

        if (response.getStatus() != 201) {
            throw new RuntimeException(
                "创建预测任务失败: " + response.getStatus() + "\n" + response.getBody()
            );
        }

        JSONObject responseJson = new JSONObject(response.getBody());
        return responseJson.getJSONObject("urls").getString("get");
    }

    /**
     * 等待预测任务完成
     */
    private Image waitForPredictionResult(String predictionUrl) throws Exception {
        long startTime = System.currentTimeMillis();
        long maxWaitMs = TimeUnit.MINUTES.toMillis(MAX_WAIT_MINUTES);

        while (true) {
            if (System.currentTimeMillis() - startTime > maxWaitMs) {
                throw new RuntimeException("预测任务超时（超过" + MAX_WAIT_MINUTES + "分钟）");
            }

            HttpResponse<String> response = Unirest.get(predictionUrl)
                    .header("Authorization", "Token " + config.getReplicateApiToken())
                    .asString();

            if (response.getStatus() != 200) {
                throw new RuntimeException(
                    "查询任务状态失败: " + response.getStatus() + "\n" + response.getBody()
                );
            }

            JSONObject responseJson = new JSONObject(response.getBody());
            String status = responseJson.getString("status");

            if ("succeeded".equals(status)) {
                String imageUrl = responseJson.getString("output");
                return new Image(imageUrl);
            } else if ("failed".equals(status) || "canceled".equals(status)) {
                throw new RuntimeException(
                    "上色任务失败或被取消: " + responseJson.optString("error", "未知错误")
                );
            }

            TimeUnit.SECONDS.sleep(POLL_INTERVAL_SECONDS);
        }
    }

    public boolean isConfigured() {
        return config.isApiTokenConfigured();
    }

    public void setApiToken(String token) {
        config.setReplicateApiToken(token);
    }
}
