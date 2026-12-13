package top.sbnew.aigcdetect;

/** API Key 无效（401）。 */
public class AuthenticationException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    public AuthenticationException(String message, String code, int httpStatus) {
        super(message, code, httpStatus);
    }
}
