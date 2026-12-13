package top.sbnew.aigcdetect;

import java.util.Map;

/**
 * 检测任务。提交接口立即返回，succeeded / failed 是终态。
 *
 * <p>result 只在 succeeded 时非空，用 {@link #textResult()} / {@link #imageResult()} 解析。
 *
 * <p>金额与时间刻意保留为字符串：cost 是十进制字符串（如 "0.0100"，单位元），
 * 服务端用 DECIMAL 存储并原样输出，解析成 double 会引入二进制浮点误差；
 * createdAt / finishedAt 是 RFC3339 字符串，是否解析成时间由调用方决定。
 */
public final class Task {

    /** 任务状态（与服务端状态机一致）。 */
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_RUNNING = "running";
    public static final String STATUS_SUCCEEDED = "succeeded";
    public static final String STATUS_FAILED = "failed";

    private final String taskId;
    private final String provider;
    private final String status;
    private final String cost;
    private final Object result;
    private final String errorCode;
    private final String errorMsg;
    private final Long latencyMs;
    private final String createdAt;
    private final String finishedAt;

    Task(String taskId, String provider, String status, String cost, Object result,
         String errorCode, String errorMsg, Long latencyMs, String createdAt, String finishedAt) {
        this.taskId = taskId;
        this.provider = provider;
        this.status = status;
        this.cost = cost;
        this.result = result;
        this.errorCode = errorCode;
        this.errorMsg = errorMsg;
        this.latencyMs = latencyMs;
        this.createdAt = createdAt;
        this.finishedAt = finishedAt;
    }

    static Task fromJson(Object raw) {
        Map<String, Object> map = Json.asObject(raw);
        Object latency = map.get("latency_ms");
        Long latencyMs = latency instanceof Number ? Long.valueOf(((Number) latency).longValue()) : null;
        return new Task(
                Json.getString(map, "task_id"),
                Json.getString(map, "provider", ""),
                Json.getString(map, "status", ""),
                Json.getString(map, "cost", ""),
                map.get("result"),
                Json.getString(map, "error_code"),
                Json.getString(map, "error_msg"),
                latencyMs,
                Json.getString(map, "created_at"),
                Json.getString(map, "finished_at"));
    }

    /** 任务 ID。 */
    public String getTaskId() {
        return taskId;
    }

    /** "zhuque-text" 或 "zhuque-image"。 */
    public String getProvider() {
        return provider;
    }

    /** pending / running / succeeded / failed。 */
    public String getStatus() {
        return status;
    }

    /** 本次实际扣费，十进制字符串，单位元（如 "0.0100"）。 */
    public String getCost() {
        return cost;
    }

    /** 终态前为 null；succeeded 后为原始结果（Map）。 */
    public Object getResult() {
        return result;
    }

    /** 失败时的错误码（如 "timeout"），成功时为 null。 */
    public String getErrorCode() {
        return errorCode;
    }

    /** 失败时的错误描述。 */
    public String getErrorMsg() {
        return errorMsg;
    }

    /** 服务端处理耗时（毫秒），可能为 null。 */
    public Long getLatencyMs() {
        return latencyMs;
    }

    /** RFC3339 创建时间字符串。 */
    public String getCreatedAt() {
        return createdAt;
    }

    /** RFC3339 结束时间字符串。 */
    public String getFinishedAt() {
        return finishedAt;
    }

    /** 是否已到终态（succeeded / failed）。 */
    public boolean isDone() {
        return isSucceeded() || isFailed();
    }

    /** 是否成功终态。 */
    public boolean isSucceeded() {
        return STATUS_SUCCEEDED.equals(status);
    }

    /** 是否失败终态。 */
    public boolean isFailed() {
        return STATUS_FAILED.equals(status);
    }

    /** 按文本任务解析 result；任务未成功或结果为空时抛 IllegalStateException。 */
    public TextResult textResult() {
        if (!isSucceeded() || result == null) {
            throw new IllegalStateException("任务 " + taskId + " 没有成功结果（status=" + status + "）");
        }
        return TextResult.fromJson(result);
    }

    /** 按图片任务解析 result；任务未成功或结果为空时抛 IllegalStateException。 */
    public ImageResult imageResult() {
        if (!isSucceeded() || result == null) {
            throw new IllegalStateException("任务 " + taskId + " 没有成功结果（status=" + status + "）");
        }
        return ImageResult.fromJson(result);
    }

    @Override
    public String toString() {
        return "Task{taskId=" + taskId + ", provider=" + provider + ", status=" + status
                + ", cost=" + cost + "}";
    }
}
