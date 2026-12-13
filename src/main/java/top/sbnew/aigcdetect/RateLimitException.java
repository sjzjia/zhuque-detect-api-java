package top.sbnew.aigcdetect;

/** 触发限流配额（429）。 */
public class RateLimitException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    public RateLimitException(String message, String code, int httpStatus) {
        super(message, code, httpStatus);
    }
}
