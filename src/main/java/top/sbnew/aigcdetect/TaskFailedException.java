package top.sbnew.aigcdetect;

/**
 * 任务进入 failed 终态。
 *
 * <p>与"请求失败"不同：请求本身是成功的，任务也在服务端落了终态。
 * 错误码挂在 {@link #getCode()}，taskId 挂在 {@link #getTaskId()}；
 * 是否退款由服务端策略决定，客户端不需要也无法干预。
 */
public class TaskFailedException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    private final String taskId;

    public TaskFailedException(String message, String code, String taskId) {
        super(message, code, 0);
        this.taskId = taskId == null ? "" : taskId;
    }

    /** 失败的任务 ID。 */
    public String getTaskId() {
        return taskId;
    }
}
