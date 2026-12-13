import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;

import top.sbnew.aigcdetect.AigcDetectClient;
import top.sbnew.aigcdetect.ImageRequest;
import top.sbnew.aigcdetect.Task;

/**
 * 图片检测示例：URL 与 Base64 两种传参。
 *
 * 跑法（无需 Maven）：
 *   javac -encoding UTF-8 -d out src/main/java/top/sbnew/aigcdetect/*.java examples/*.java
 *   set AIGC_DETECT_API_KEY=sk-zq-xxxx          # Windows
 *   export AIGC_DETECT_API_KEY=sk-zq-xxxx       # macOS / Linux
 *   java -cp out DetectImage https://example.com/a.png
 *   java -cp out DetectImage ./local.png
 */
public final class DetectImage {

    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("AIGC_DETECT_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) {
            System.out.println("请先设置环境变量 AIGC_DETECT_API_KEY");
            return;
        }
        if (args.length < 1) {
            System.out.println("用法: java -cp out DetectImage <图片 URL 或本地路径>");
            return;
        }

        AigcDetectClient client = AigcDetectClient.of(apiKey);
        String target = args[0];

        Task task;
        if (target.startsWith("http://") || target.startsWith("https://")) {
            task = client.detectImage(ImageRequest.ofUrl(target));
        } else {
            Path path = Paths.get(target);
            String base64 = Base64.getEncoder().encodeToString(Files.readAllBytes(path));
            task = client.detectImage(ImageRequest.ofBase64(base64));
        }

        System.out.println("task_id:    " + task.getTaskId());
        System.out.println("扣费:       " + task.getCost() + " 元");
        System.out.println("AI 生成置信度: " + task.imageResult().getConfidence());
    }
}
