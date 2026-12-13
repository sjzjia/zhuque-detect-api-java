package top.sbnew.aigcdetect;

/**
 * 所有 SDK 异常的父类。
 *
 * <p>错误码取值与服务端一一对应：
 *
 * <pre>
 * invalid_param / missing_idempotency_key   400 ValidationException
 * invalid_api_key                            401 AuthenticationException
 * insufficient_balance                       402 InsufficientBalanceException
 * provider_disabled                          403 ProviderDisabledException
 * not_found                                  404 NotFoundException
 * quota_exceeded                             429 RateLimitException
 * timeout / internal_error / 5xx             ServerException
 * </pre>
 *
 * <p>不认识的错误码落回本类，{@link #getCode()} 与 {@link #getHttpStatus()}
 * 仍然保留，不丢信息。
 */
public class AigcDetectException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 业务错误码，如 "insufficient_balance"；网络层错误为空串。 */
    private final String code;

    /** HTTP 状态码，网络层错误为 0。 */
    private final int httpStatus;

    public AigcDetectException(String message) {
        this(message, "", 0);
    }

    public AigcDetectException(String message, String code, int httpStatus) {
        super(message);
        this.code = code == null ? "" : code;
        this.httpStatus = httpStatus;
    }

    /** 业务错误码，如 "insufficient_balance"；网络层错误为空串。 */
    public String getCode() {
        return code;
    }

    /** HTTP 状态码，网络层错误为 0。 */
    public int getHttpStatus() {
        return httpStatus;
    }
}
