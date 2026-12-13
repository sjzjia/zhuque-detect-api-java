package top.sbnew.aigcdetect;

/** 该检测能力当前停用（403）。 */
public class ProviderDisabledException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    public ProviderDisabledException(String message, String code, int httpStatus) {
        super(message, code, httpStatus);
    }
}
