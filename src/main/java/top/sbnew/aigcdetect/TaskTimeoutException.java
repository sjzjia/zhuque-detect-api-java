package top.sbnew.aigcdetect;

/**
 * 轮询超时：超过等待上限任务仍未到终态。
 *
 * <p>任务还在服务端继续执行，不会丢失。拿到 {@link #getTaskId()} 后随时可以
 * {@code client.getTask(taskId)} 继续查，不要重新提交——那会再扣一次费。
 */
public class TaskTimeoutException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    private final String taskId;
    private final long elapsedMillis;

    public TaskTimeoutException(String taskId, long elapsedMillis) {
        super(String.format(
                "任务 %s 轮询 %.0fs 未到终态，可稍后用 getTask() 继续查询，请勿重新提交",
                taskId, elapsedMillis / 1000.0), "", 0);
        this.taskId = taskId == null ? "" : taskId;
        this.elapsedMillis = elapsedMillis;
    }

    /** 超时的任务 ID。 */
    public String getTaskId() {
        return taskId;
    }

    /** 已经等待的毫秒数。 */
    public long getElapsedMillis() {
        return elapsedMillis;
    }
}
