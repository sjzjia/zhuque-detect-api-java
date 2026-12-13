package top.sbnew.aigcdetect;

/** 账户余额不足（402），提交即扣费因此请求被拒绝，未产生任务。 */
public class InsufficientBalanceException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    public InsufficientBalanceException(String message, String code, int httpStatus) {
        super(message, code, httpStatus);
    }
}
