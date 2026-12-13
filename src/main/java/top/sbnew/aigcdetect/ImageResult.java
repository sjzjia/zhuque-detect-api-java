package top.sbnew.aigcdetect;

import java.util.Map;

/**
 * 图片检测结果：AI 生成置信度。
 *
 * <p>上游把置信度放在 {@code result.data.confidence}，这里摊平成
 * {@link #getConfidence()}，调用方不用再走两层 Map。
 */
public final class ImageResult {

    private final String status;
    private final double confidence;
    private final String message;

    ImageResult(String status, double confidence, String message) {
        this.status = status;
        this.confidence = confidence;
        this.message = message;
    }

    static ImageResult fromJson(Object raw) {
        Map<String, Object> map = Json.asObject(raw);
        Map<String, Object> data = Json.asObject(map.get("data"));
        return new ImageResult(
                Json.getString(map, "status", ""),
                Json.getDouble(data, "confidence", 0.0),
                Json.getString(map, "message"));
    }

    /** 上游状态，成功为 "success"。 */
    public String getStatus() {
        return status;
    }

    /** AI 生成置信度。 */
    public double getConfidence() {
        return confidence;
    }

    /** 上游附加信息，可能为 null。 */
    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return "ImageResult{status=" + status + ", confidence=" + confidence + "}";
    }
}
