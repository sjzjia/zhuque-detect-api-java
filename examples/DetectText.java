import top.sbnew.aigcdetect.AigcDetectClient;
import top.sbnew.aigcdetect.SegmentLabel;
import top.sbnew.aigcdetect.Task;
import top.sbnew.aigcdetect.TextResult;

/**
 * 文本检测示例：三分类分段标注 + 标签占比。
 *
 * 跑法（无需 Maven）：
 *   javac -encoding UTF-8 -d out src/main/java/top/sbnew/aigcdetect/*.java examples/*.java
 *   set AIGC_DETECT_API_KEY=sk-zq-xxxx          # Windows
 *   export AIGC_DETECT_API_KEY=sk-zq-xxxx       # macOS / Linux
 *   java -cp out DetectText
 */
public final class DetectText {

    private static final String TEXT = "大模型的输出有一个典型特征：句式均匀、缺少具体细节。\n"
            + "而这一段是人随手写的——今天早上出门的时候，楼下的猫又蹲在快递柜上面，\n"
            + "看见我也不跑，就那么看着，好像我欠它一条小鱼干。";

    public static void main(String[] args) {
        String apiKey = System.getenv("AIGC_DETECT_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) {
            System.out.println("请先设置环境变量 AIGC_DETECT_API_KEY");
            return;
        }

        AigcDetectClient client = AigcDetectClient.of(apiKey);

        // isMerge(false) 得到细分段：每段独立置信度，落在 segmentLabels
        Task task = client.detectText(TEXT, false);
        TextResult result = task.textResult();

        System.out.println("task_id:          " + task.getTaskId());
        System.out.println("扣费:             " + task.getCost() + " 元");
        System.out.println("整体置信度:       softmax=" + result.getSoftmaxConfidence()
                + "  ratio=" + result.getRatioConfidence());
        System.out.println("标签占比:         " + result.getLabelsRatio());
        System.out.printf("AI（含疑似）合计: %.0f%%%n", result.getAiRatio() * 100);
        System.out.println("--------------------------------------------------");

        for (SegmentLabel segment : result.getSegmentLabels()) {
            // position 是 [start, length]，第二项是段长不是结束下标
            int start = segment.getStart();
            int end = start + segment.getLength();
            String original = TEXT.substring(Math.min(start, TEXT.length()),
                    Math.min(end, TEXT.length()));
            System.out.printf("  [%s conf=%.2f] %s%n",
                    segment.getLabelName(), segment.getConf(), original);
        }
    }
}
