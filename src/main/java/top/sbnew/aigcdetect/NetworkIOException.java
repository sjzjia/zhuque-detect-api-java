package top.sbnew.aigcdetect;

/**
 * 网络层错误（超时 / 连接失败），SDK 内部用于判定"提交是否值得重试"。
 *
 * <p>只有这类错误可以安全重试——请求确实没有拿到响应，幂等键才能兜底。
 * 使用方仍可以按 {@link AigcDetectException} 统一捕获。
 */
public class NetworkIOException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    public NetworkIOException(String message, Throwable cause) {
        super(message, "", 0);
        if (cause != null) {
            initCause(cause);
        }
    }
}
