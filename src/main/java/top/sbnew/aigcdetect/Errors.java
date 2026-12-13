package top.sbnew.aigcdetect;

/** 把 HTTP 状态码 + 业务错误码映射成具体异常；未知组合落回父类。 */
final class Errors {

    private Errors() {
    }

    static AigcDetectException fromHttp(int status, String code, String message) {
        String safeMessage = (message == null || message.isEmpty()) ? "请求失败" : message;
        String safeCode = code == null ? "" : code;

        if (status >= 500) {
            return new ServerException(safeMessage, safeCode, status);
        }
        switch (status) {
            case 400:
                return new ValidationException(safeMessage, safeCode, status);
            case 401:
                return new AuthenticationException(safeMessage, safeCode, status);
            case 402:
                return new InsufficientBalanceException(safeMessage, safeCode, status);
            case 403:
                return new ProviderDisabledException(safeMessage, safeCode, status);
            case 404:
                return new NotFoundException(safeMessage, safeCode, status);
            case 429:
                return new RateLimitException(safeMessage, safeCode, status);
            default:
                return new AigcDetectException(safeMessage, safeCode, status);
        }
    }
}
