package top.sbnew.aigcdetect;

/** taskId 不存在或不属于当前 Key（404）。 */
public class NotFoundException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    public NotFoundException(String message, String code, int httpStatus) {
        super(message, code, httpStatus);
    }
}
