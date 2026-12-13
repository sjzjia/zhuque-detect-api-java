package top.sbnew.aigcdetect;

/** 请求参数不合法（400），含缺少 Idempotency-Key 的情况。 */
public class ValidationException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message, String code, int httpStatus) {
        super(message, code, httpStatus);
    }
}
