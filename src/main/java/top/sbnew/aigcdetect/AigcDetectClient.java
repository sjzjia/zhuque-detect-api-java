package top.sbnew.aigcdetect;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 客户端：提交、幂等重试、轮询与查询。
 *
 * <pre>{@code
 * AigcDetectClient client = AigcDetectClient.of("sk-zq-xxxx");
 * Task task = client.detectText("待检测的文本", false);   // false = 细分段
 * TextResult result = task.textResult();
 * System.out.println(result.getSoftmaxConfidence() + " " + result.getLabelsRatio());
 * }</pre>
 *
 * <p>两个提交接口（detectText / detectImage）默认内置完整流程：
 *
 * <ol>
 *   <li>自动生成 Idempotency-Key（提交即扣费，网络重试复用同一个 Key，
 *       服务端据此去重、不会重复扣费）；</li>
 *   <li>提交成功后自动轮询，直到 succeeded / failed，无需手写循环；</li>
 *   <li>任务失败时抛 {@link TaskFailedException}（可关），轮询超时抛
 *       {@link TaskTimeoutException}（任务不丢，可继续查）。</li>
 * </ol>
 *
 * <p>需要自行控制轮询节奏时，用 submitText / submitImage + getTask。
 * 运行时零第三方依赖：只用 JDK 自带的 HttpURLConnection 与内置 JSON 编解码器。
 */
public final class AigcDetectClient {

    /** 默认 API 根地址。 */
    public static final String DEFAULT_BASE_URL = "https://sbnew.top";
    /** 单次 HTTP 请求默认超时。 */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);
    /** 默认轮询间隔。 */
    public static final Duration DEFAULT_POLL_INTERVAL = Duration.ofSeconds(2);
    /** 默认轮询总时长上限。 */
    public static final Duration DEFAULT_MAX_POLL_TIME = Duration.ofSeconds(180);

    /** 提交请求的网络层重试次数（幂等键不变，服务端不会重复扣费）。 */
    private static final int SUBMIT_RETRIES = 2;
    private static final String USER_AGENT = "aigc-detect-java/0.1.0";

    private final String apiKey;
    private final String baseUrl;
    private final long timeoutMillis;
    private final long pollIntervalMillis;
    private final long maxPollTimeMillis;

    private AigcDetectClient(Builder builder) {
        this.apiKey = builder.apiKey;
        this.baseUrl = builder.baseUrl;
        this.timeoutMillis = builder.timeout.toMillis();
        this.pollIntervalMillis = builder.pollInterval.toMillis();
        this.maxPollTimeMillis = builder.maxPollTime.toMillis();
    }

    /** 用默认参数创建客户端。 */
    public static AigcDetectClient of(String apiKey) {
        return builder(apiKey).build();
    }

    /** 创建 Builder，覆盖地址、超时、轮询参数。 */
    public static Builder builder(String apiKey) {
        return new Builder(apiKey);
    }

    /** 客户端参数构造器。 */
    public static final class Builder {

        private final String apiKey;
        private String baseUrl = DEFAULT_BASE_URL;
        private Duration timeout = DEFAULT_TIMEOUT;
        private Duration pollInterval = DEFAULT_POLL_INTERVAL;
        private Duration maxPollTime = DEFAULT_MAX_POLL_TIME;

        private Builder(String apiKey) {
            this.apiKey = apiKey;
        }

        /** 指定 API 根地址。生产环境与站点同源，自建 / 私有部署时传自己的地址。 */
        public Builder baseUrl(String baseUrl) {
            if (baseUrl != null && !baseUrl.isEmpty()) {
                this.baseUrl = baseUrl;
            }
            return this;
        }

        /** 单次 HTTP 请求超时。 */
        public Builder timeout(Duration timeout) {
            if (timeout != null) {
                this.timeout = timeout;
            }
            return this;
        }

        /** 自动轮询的间隔。 */
        public Builder pollInterval(Duration pollInterval) {
            if (pollInterval != null) {
                this.pollInterval = pollInterval;
            }
            return this;
        }

        /** 单次等待任务终态的总时长上限，超时抛 {@link TaskTimeoutException}。 */
        public Builder maxPollTime(Duration maxPollTime) {
            if (maxPollTime != null) {
                this.maxPollTime = maxPollTime;
            }
            return this;
        }

        public AigcDetectClient build() {
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalArgumentException("apiKey 不能为空：在控制台「API 密钥」页创建");
            }
            String normalizedBase = baseUrl.trim();
            while (normalizedBase.endsWith("/")) {
                normalizedBase = normalizedBase.substring(0, normalizedBase.length() - 1);
            }
            this.baseUrl = normalizedBase;
            return new AigcDetectClient(this);
        }
    }

    // ------------------------------------------------------------------
    // 请求对象
    // ------------------------------------------------------------------

    /** 文本检测请求参数。 */
    public static final class TextRequest {

        private final String text;
        private Boolean isMerge;
        private String idempotencyKey;
        private boolean wait = true;
        private boolean raiseOnFailure = true;
        private Duration maxPollTime;

        private TextRequest(String text) {
            if (text == null) {
                throw new IllegalArgumentException("text 不能为 null");
            }
            this.text = text;
        }

        /** 待检测文本，上限 20000 字符（按 Unicode 字符计，不是字节）。 */
        public static TextRequest of(String text) {
            return new TextRequest(text);
        }

        /**
         * 分段粒度。语义容易记反——<b>false 才是细分段</b>（每段独立置信度，
         * 落在 segmentLabels）；不调本方法或传 true 走上游默认的粗粒度合并。
         */
        public TextRequest isMerge(boolean isMerge) {
            this.isMerge = Boolean.valueOf(isMerge);
            return this;
        }

        /** 不传则自动生成。复用旧 Key 会直接返回上一次的任务。 */
        public TextRequest idempotencyKey(String idempotencyKey) {
            this.idempotencyKey = idempotencyKey;
            return this;
        }

        /** 只提交，不等待结果。 */
        public TextRequest noWait() {
            this.wait = false;
            return this;
        }

        /** 任务失败时是否抛 {@link TaskFailedException}，默认 true。 */
        public TextRequest raiseOnFailure(boolean raiseOnFailure) {
            this.raiseOnFailure = raiseOnFailure;
            return this;
        }

        /** 本次等待的时长上限，覆盖客户端默认值。 */
        public TextRequest maxPollTime(Duration maxPollTime) {
            this.maxPollTime = maxPollTime;
            return this;
        }
    }

    /** 图片检测请求参数：imageUrl 与 imageBase64 二选一。 */
    public static final class ImageRequest {

        private final String imageUrl;
        private final String imageBase64;
        private String idempotencyKey;
        private boolean wait = true;
        private boolean raiseOnFailure = true;
        private Duration maxPollTime;

        private ImageRequest(String imageUrl, String imageBase64) {
            if ((imageUrl == null) == (imageBase64 == null)) {
                throw new IllegalArgumentException("imageUrl 与 imageBase64 必须二选一");
            }
            this.imageUrl = imageUrl;
            this.imageBase64 = imageBase64;
        }

        /** 图片公网地址（http/https）。 */
        public static ImageRequest ofUrl(String imageUrl) {
            return new ImageRequest(imageUrl, null);
        }

        /**
         * 图片 Base64 编码（不含 data: 前缀也可）。
         * 解码后需 &gt;300×300 像素、≤10MB，jpg/png/webp。
         */
        public static ImageRequest ofBase64(String imageBase64) {
            return new ImageRequest(null, imageBase64);
        }

        /** 不传则自动生成。复用旧 Key 会直接返回上一次的任务。 */
        public ImageRequest idempotencyKey(String idempotencyKey) {
            this.idempotencyKey = idempotencyKey;
            return this;
        }

        /** 只提交，不等待结果。 */
        public ImageRequest noWait() {
            this.wait = false;
            return this;
        }

        /** 任务失败时是否抛 {@link TaskFailedException}，默认 true。 */
        public ImageRequest raiseOnFailure(boolean raiseOnFailure) {
            this.raiseOnFailure = raiseOnFailure;
            return this;
        }

        /** 本次等待的时长上限，覆盖客户端默认值。 */
        public ImageRequest maxPollTime(Duration maxPollTime) {
            this.maxPollTime = maxPollTime;
            return this;
        }
    }

    // ------------------------------------------------------------------
    // 高层 API：提交 + 自动等待
    // ------------------------------------------------------------------

    /** 提交文本检测并等待结果。 */
    public Task detectText(String text) {
        return detectText(TextRequest.of(text));
    }

    /**
     * 提交文本检测并等待结果。
     *
     * @param text    待检测文本
     * @param isMerge false 才是细分段
     */
    public Task detectText(String text, boolean isMerge) {
        return detectText(TextRequest.of(text).isMerge(isMerge));
    }

    /**
     * 提交文本检测并等待结果（默认）。
     *
     * @throws ValidationException           文本为空或超长（未扣费）
     * @throws AuthenticationException       Key 无效
     * @throws InsufficientBalanceException  余额不足（未扣费）
     * @throws TaskFailedException           任务终态 failed
     * @throws TaskTimeoutException          等待超时（任务不丢，继续 getTask）
     */
    public Task detectText(TextRequest request) {
        Task task = submitText(request);
        if (!request.wait) {
            return task;
        }
        return waitForTask(task.getTaskId(), request.maxPollTime, request.raiseOnFailure);
    }

    /** 提交图片检测并等待结果（默认）。 */
    public Task detectImage(ImageRequest request) {
        Task task = submitImage(request);
        if (!request.wait) {
            return task;
        }
        return waitForTask(task.getTaskId(), request.maxPollTime, request.raiseOnFailure);
    }

    /** 提交图片检测并等待结果（默认）。 */
    public Task detectImage(String imageUrl) {
        return detectImage(ImageRequest.ofUrl(imageUrl));
    }

    // ------------------------------------------------------------------
    // 低层 API：只提交 / 只查询 / 只等待
    // ------------------------------------------------------------------

    /** 提交文本检测，立即返回 pending / running 状态的 Task，不等待结果。 */
    public Task submitText(TextRequest request) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("text", request.text);
        if (request.isMerge != null) {
            body.put("is_merge", request.isMerge);
        }
        return submit("/v1/text/classify", body, request.idempotencyKey);
    }

    /** 提交图片检测，立即返回 Task，不等待结果。 */
    public Task submitImage(ImageRequest request) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        if (request.imageUrl != null) {
            body.put("image_url", request.imageUrl);
        } else {
            body.put("image_base64", request.imageBase64);
        }
        return submit("/v1/image/classify", body, request.idempotencyKey);
    }

    /** 查询单个任务的当前状态与结果。幂等 GET，可无限次调用。 */
    public Task getTask(String taskId) {
        if (taskId == null || taskId.trim().isEmpty()) {
            throw new IllegalArgumentException("taskId 不能为空");
        }
        Object data = request("GET", "/v1/tasks/" + encodePathSegment(taskId), null, null, null);
        return Task.fromJson(data);
    }

    /** 轮询任务直到终态（失败抛 {@link TaskFailedException}）。 */
    public Task waitForTask(String taskId) {
        return waitForTask(taskId, null, true);
    }

    /**
     * 轮询任务直到终态。
     *
     * @param taskId         任务 ID
     * @param maxPollTime    本次等待的时长上限，null 用客户端默认值
     * @param raiseOnFailure true 时任务 failed 抛 {@link TaskFailedException}，
     *                       false 时返回 status="failed" 的 Task 由调用方处理
     */
    public Task waitForTask(String taskId, Duration maxPollTime, boolean raiseOnFailure) {
        long budget = maxPollTime == null ? maxPollTimeMillis : maxPollTime.toMillis();
        long started = System.currentTimeMillis();
        while (true) {
            Task task = getTask(taskId);
            if (task.isDone()) {
                if (task.isFailed() && raiseOnFailure) {
                    String code = task.getErrorCode() == null ? "" : task.getErrorCode();
                    String message = "任务 " + taskId + " 失败：" + code
                            + (task.getErrorMsg() == null ? "" : " " + task.getErrorMsg());
                    throw new TaskFailedException(message, code, taskId);
                }
                return task;
            }
            long elapsed = System.currentTimeMillis() - started;
            if (elapsed >= budget) {
                throw new TaskTimeoutException(taskId, elapsed);
            }
            sleep(pollIntervalMillis);
        }
    }

    /** 分页查询调用记录（默认 limit=20、offset=0）。 */
    public UsagePage listUsage() {
        return listUsage(20, 0);
    }

    /** 分页查询调用记录，响应含 total（判断有没有下一页不要靠数条数）。 */
    public UsagePage listUsage(int limit, int offset) {
        String query = "limit=" + limit + "&offset=" + offset;
        Object data = request("GET", "/v1/usage", null, query, null);
        return UsagePage.fromJson(data);
    }

    /** 查询当前计价规则（公开接口，Key 无效也能调用）。 */
    public List<PricingRule> getPricing() {
        Object data = request("GET", "/v1/pricing", null, null, null);
        List<PricingRule> rules = new ArrayList<PricingRule>();
        for (Object item : Json.asList(data)) {
            rules.add(PricingRule.fromJson(item));
        }
        return Collections.unmodifiableList(rules);
    }

    // ------------------------------------------------------------------
    // 内部实现
    // ------------------------------------------------------------------

    /**
     * 带网络重试的提交：重试复用同一 Idempotency-Key，服务端返回同一任务。
     *
     * <p>只有超时 / 连接失败会重试——请求确实没有到达或没有得到响应，幂等键才能兜底。
     * HTTP 4xx/5xx 是服务端的明确答复，重试没有意义。
     */
    private Task submit(String path, Map<String, Object> body, String idempotencyKey) {
        String key = (idempotencyKey == null || idempotencyKey.isEmpty())
                ? "java-" + UUID.randomUUID()
                : idempotencyKey;
        Map<String, String> headers = new LinkedHashMap<String, String>();
        headers.put("Idempotency-Key", key);

        AigcDetectException lastError = null;
        for (int attempt = 0; attempt <= SUBMIT_RETRIES; attempt++) {
            try {
                Object data = request("POST", path, body, null, headers);
                return Task.fromJson(data);
            } catch (NetworkIOException e) {
                lastError = e;
                sleep(500L);
            }
        }
        throw new AigcDetectException("提交失败（已重试 " + SUBMIT_RETRIES + " 次）："
                + (lastError == null ? "" : lastError.getMessage()));
    }

    /**
     * 发请求并解包统一响应体 {code, message, data}。
     *
     * <p>成功（code == "ok"）返回 data；否则按 HTTP 状态码映射异常。
     * 带错误响应的 HTTP 状态由服务端保证与 code 一致，但这里以响应体为准解析，
     * 避免个别网关把 4xx/5xx 改写成自己的 HTML 错误页时误判成功。
     */
    private Object request(String method, String path, Map<String, Object> body,
                           String query, Map<String, String> extraHeaders) {
        HttpURLConnection conn = null;
        try {
            String endpoint = baseUrl + path + (query == null || query.isEmpty() ? "" : "?" + query);
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout((int) timeoutMillis);
            conn.setReadTimeout((int) timeoutMillis);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", USER_AGENT);
            if (extraHeaders != null) {
                for (Map.Entry<String, String> header : extraHeaders.entrySet()) {
                    conn.setRequestProperty(header.getKey(), header.getValue());
                }
            }

            if (body != null) {
                byte[] raw = Json.write(body).getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setFixedLengthStreamingMode(raw.length);
                OutputStream output = conn.getOutputStream();
                try {
                    output.write(raw);
                } finally {
                    output.close();
                }
            }

            int status = conn.getResponseCode();
            String text = readAll(status >= 400 ? conn.getErrorStream() : conn.getInputStream());

            Object parsed = null;
            boolean parsedOk = true;
            try {
                parsed = Json.parse(text);
            } catch (RuntimeException e) {
                parsedOk = false;
            }
            if (!parsedOk) {
                if (isOk(status)) {
                    throw new AigcDetectException("响应不是合法 JSON（HTTP " + status + "）", "", status);
                }
                throw Errors.fromHttp(status, "bad_gateway", snippet(text));
            }

            Map<String, Object> envelope = Json.asObject(parsed);
            String code = Json.getString(envelope, "code", "");
            if ("ok".equals(code)) {
                return envelope.get("data");
            }

            String message = Json.getString(envelope, "message", "");
            if (isOk(status)) {
                // HTTP 200 但 code != ok：异常状态，不要吞
                throw new AigcDetectException(message.isEmpty() ? "请求失败" : message, code, status);
            }
            throw Errors.fromHttp(status, code, message);
        } catch (IOException e) {
            throw new NetworkIOException("网络错误：" + e.getMessage(), e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static boolean isOk(int status) {
        return status >= 200 && status < 300;
    }

    private static String readAll(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = stream.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            stream.close();
        }
    }

    private static String snippet(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 200 ? text.substring(0, 200) : text;
    }

    private static String encodePathSegment(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return value;
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AigcDetectException("等待被中断：" + e.getMessage(), "", 0);
        }
    }
}
