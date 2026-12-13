package top.sbnew.aigcdetect;

/** 服务端错误（5xx），含 timeout / internal_error。 */
public class ServerException extends AigcDetectException {

    private static final long serialVersionUID = 1L;

    public ServerException(String message, String code, int httpStatus) {
        super(message, code, httpStatus);
    }
}
