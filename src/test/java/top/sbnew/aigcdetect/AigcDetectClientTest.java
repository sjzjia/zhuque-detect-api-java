package top.sbnew.aigcdetect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import top.sbnew.aigcdetect.AigcDetectClient.ImageRequest;
import top.sbnew.aigcdetect.AigcDetectClient.TextRequest;

/**
 * 单元测试：用 JDK 自带的 HttpServer 起本地假服务，不访问真实接口。
 * 跑法：mvn test
 */
class AigcDetectClientTest {

    /** 一条预设响应。 */
    private static final class Canned {

        final int status;
        final String body;

        Canned(int status, String body) {
            this.status = status;
            this.body = body;
        }

        static Canned ok(String dataJson) {
            return new Canned(200, "{\"code\":\"ok\",\"data\":" + dataJson + "}");
        }
    }

    private HttpServer server;
    private final List<String> requests = new CopyOnWriteArrayList<String>();

    private static final String TEXT_RESULT = "{"
            + "\"status\":\"success\","
            + "\"softmax_confidence\":0.93,"
            + "\"ratio_confidence\":0.87,"
            + "\"labels_ratio\":{\"0\":0.3,\"1\":0.55,\"2\":0.15},"
            + "\"segment_labels\":["
            + "{\"text\":\"第一段\",\"label\":0,\"conf\":0.91,\"order\":0,\"position\":[0,3]},"
            + "{\"text\":\"第二段\",\"label\":1,\"conf\":0.88,\"order\":1,\"position\":[3,3]}"
            + "]}";

    private static String taskJson(String status, String result, String errorCode) {
        StringBuilder sb = new StringBuilder();
        sb.append('{')
                .append("\"task_id\":\"01TEST\",")
                .append("\"provider\":\"zhuque-text\",")
                .append("\"status\":\"").append(status).append("\",")
                .append("\"cost\":\"0.0100\",")
                .append("\"result\":").append(result == null ? "null" : result).append(',')
                .append("\"latency_ms\":1200,")
                .append("\"created_at\":\"2026-10-16T10:00:00+08:00\",")
                .append("\"finished_at\":\"2026-10-16T10:00:02+08:00\"");
        if (errorCode != null) {
            sb.append(",\"error_code\":\"").append(errorCode).append("\",\"error_msg\":\"boom\"");
        }
        sb.append('}');
        return sb.toString();
    }

    private void startServer(final Canned... responses) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final int[] index = {0};
        server.createContext("/", (HttpExchange exchange) -> {
            String body = readBody(exchange.getRequestBody());
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath()
                    + " idem=" + exchange.getRequestHeaders().getFirst("Idempotency-Key")
                    + " body=" + body);

            Canned canned = responses[Math.min(index[0], responses.length - 1)];
            index[0]++;

            byte[] raw = canned.body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(canned.status, raw.length);
            OutputStream out = exchange.getResponseBody();
            try {
                out.write(raw);
            } finally {
                out.close();
            }
        });
        server.start();
    }

    private AigcDetectClient newClient(Canned... responses) throws IOException {
        startServer(responses);
        return AigcDetectClient.builder("sk-zq-test")
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .pollInterval(Duration.ZERO)
                .timeout(Duration.ofSeconds(5))
                .build();
    }

    private static String readBody(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        while ((read = in.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        in.close();
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void detectTextFullFlow() throws IOException {
        AigcDetectClient client = newClient(
                Canned.ok(taskJson("pending", null, null)),
                Canned.ok(taskJson("succeeded", TEXT_RESULT, null)));

        Task task = client.detectText(TextRequest.of("测试文本").isMerge(false));

        assertTrue(task.isSucceeded());
        assertEquals("0.0100", task.getCost());

        TextResult result = task.textResult();
        assertEquals(0.93, result.getSoftmaxConfidence(), 1e-9);
        assertEquals(0.15, result.getLabelsRatio().get("2"), 1e-9);
        assertEquals(0.70, result.getAiRatio(), 1e-6);
        assertEquals(2, result.getSegmentLabels().size());

        SegmentLabel second = result.getSegmentLabels().get(1);
        assertEquals(3, second.getStart());
        assertEquals(3, second.getLength());
        assertEquals("AI", second.getLabelName());
        assertEquals("人工", result.getSegmentLabels().get(0).getLabelName());

        assertTrue(requests.get(0).startsWith("POST /v1/text/classify"));
        assertTrue(requests.get(0).contains("\"text\":\"测试文本\""));
        assertTrue(requests.get(0).contains("\"is_merge\":false"));
        assertTrue(requests.get(0).contains("idem=java-"));
        assertTrue(requests.get(1).startsWith("GET /v1/tasks/01TEST"));
    }

    @Test
    void failedTaskRaisesWithTaskIdAndCode() throws IOException {
        AigcDetectClient client = newClient(
                Canned.ok(taskJson("pending", null, null)),
                Canned.ok(taskJson("failed", null, "timeout")));

        TaskFailedException error = assertThrows(TaskFailedException.class,
                () -> client.detectText("测试文本"));
        assertEquals("01TEST", error.getTaskId());
        assertEquals("timeout", error.getCode());
    }

    @Test
    void failedTaskCanBeReturnedInsteadOfThrown() throws IOException {
        AigcDetectClient client = newClient(
                Canned.ok(taskJson("pending", null, null)),
                Canned.ok(taskJson("failed", null, "timeout")));

        Task task = client.detectText(TextRequest.of("测试文本").raiseOnFailure(false));
        assertTrue(task.isFailed());
        assertEquals("timeout", task.getErrorCode());
    }

    @Test
    void isMergeIsOmittedWhenNotSet() throws IOException {
        AigcDetectClient client = newClient(Canned.ok(taskJson("pending", null, null)));

        client.submitText(TextRequest.of("文本"));
        assertFalse(requests.get(0).contains("is_merge"));
    }

    @Test
    void pollTimeoutKeepsTaskId() throws IOException {
        AigcDetectClient client = newClient(
                Canned.ok(taskJson("pending", null, null)),
                Canned.ok(taskJson("pending", null, null)));

        TaskTimeoutException error = assertThrows(TaskTimeoutException.class,
                () -> client.detectText(TextRequest.of("文本").maxPollTime(Duration.ZERO)));
        assertEquals("01TEST", error.getTaskId());
    }

    @Test
    void imageRequestRequiresExactlyOneSource() {
        assertThrows(IllegalArgumentException.class, () -> ImageRequest.ofUrl(null));
        assertThrows(IllegalArgumentException.class, () -> ImageRequest.ofBase64(null));
        assertNotNull(ImageRequest.ofUrl("https://a.com/1.png"));
        assertNotNull(ImageRequest.ofBase64("aGVsbG8="));
    }

    @Test
    void imageResultReadsNestedConfidence() throws IOException {
        String payload = "{"
                + "\"task_id\":\"01IMG\",\"provider\":\"zhuque-image\",\"status\":\"succeeded\","
                + "\"cost\":\"0.0200\",\"result\":{\"status\":\"success\",\"data\":{\"confidence\":0.77}}}";
        AigcDetectClient client = newClient(Canned.ok(payload));

        Task task = client.detectImage(ImageRequest.ofUrl("https://a.com/1.png").noWait());
        assertEquals(0.77, task.imageResult().getConfidence(), 1e-9);
        assertTrue(requests.get(0).contains("\"image_url\":\"https://a.com/1.png\""));
    }

    @Test
    void insufficientBalanceMapsToSpecificException() throws IOException {
        AigcDetectClient client = newClient(new Canned(402,
                "{\"code\":\"insufficient_balance\",\"message\":\"余额不足，请先充值\"}"));

        InsufficientBalanceException error = assertThrows(InsufficientBalanceException.class,
                () -> client.submitText(TextRequest.of("文本")));
        assertEquals(402, error.getHttpStatus());
        assertEquals("insufficient_balance", error.getCode());
    }

    @Test
    void htmlErrorPageFallsBackToServerException() throws IOException {
        AigcDetectClient client = newClient(new Canned(502, "<html>Bad Gateway</html>"));

        assertThrows(ServerException.class, () -> client.getTask("01TEST"));
    }

    @Test
    void usageAndPricingAreParsed() throws IOException {
        AigcDetectClient client = newClient(
                Canned.ok("{\"list\":[" + taskJson("succeeded", null, null) + "],\"total\":1,\"limit\":5,\"offset\":10}"),
                Canned.ok("[{\"provider\":\"zhuque-text\",\"charge_mode\":\"per_unit\",\"unit_size\":1000,"
                        + "\"unit_price\":\"0.0100\",\"min_charge\":\"0.0100\",\"enabled\":1,"
                        + "\"updated_at\":\"2026-10-01T00:00:00+08:00\"}]"));

        UsagePage usage = client.listUsage(5, 10);
        assertEquals(1, usage.getTotal());
        assertEquals("01TEST", usage.getList().get(0).getTaskId());
        assertTrue(requests.get(0).startsWith("GET /v1/usage"));

        List<PricingRule> rules = client.getPricing();
        assertEquals(1, rules.size());
        assertEquals("per_unit", rules.get(0).getChargeMode());
        assertEquals("0.0100", rules.get(0).getUnitPrice());
    }

    @Test
    void parsingMissingResultThrows() throws IOException {
        AigcDetectClient client = newClient(Canned.ok(taskJson("pending", null, null)));

        Task task = client.getTask("01TEST");
        assertThrows(IllegalStateException.class, task::textResult);
    }
}
