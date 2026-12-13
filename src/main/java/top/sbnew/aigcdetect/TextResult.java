package top.sbnew.aigcdetect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 文本检测结果（任务 succeeded 后 result 字段的结构）。 */
public final class TextResult {

    private final String status;
    private final double softmaxConfidence;
    private final double ratioConfidence;
    private final Map<String, Double> labelsRatio;
    private final List<SegmentLabel> segmentLabels;
    private final String msg;

    TextResult(String status,
               double softmaxConfidence,
               double ratioConfidence,
               Map<String, Double> labelsRatio,
               List<SegmentLabel> segmentLabels,
               String msg) {
        this.status = status;
        this.softmaxConfidence = softmaxConfidence;
        this.ratioConfidence = ratioConfidence;
        this.labelsRatio = Collections.unmodifiableMap(new LinkedHashMap<String, Double>(labelsRatio));
        this.segmentLabels = Collections.unmodifiableList(new ArrayList<SegmentLabel>(segmentLabels));
        this.msg = msg;
    }

    static TextResult fromJson(Object raw) {
        Map<String, Object> map = Json.asObject(raw);

        Map<String, Double> ratios = new LinkedHashMap<String, Double>();
        for (Map.Entry<String, Object> entry : Json.asObject(map.get("labels_ratio")).entrySet()) {
            if (entry.getValue() instanceof Number) {
                ratios.put(entry.getKey(), ((Number) entry.getValue()).doubleValue());
            }
        }

        List<SegmentLabel> labels = new ArrayList<SegmentLabel>();
        for (Object item : Json.asList(map.get("segment_labels"))) {
            labels.add(SegmentLabel.fromJson(item));
        }

        return new TextResult(
                Json.getString(map, "status", ""),
                Json.getDouble(map, "softmax_confidence", 0.0),
                Json.getDouble(map, "ratio_confidence", 0.0),
                ratios,
                labels,
                Json.getString(map, "msg"));
    }

    /** 上游状态，成功为 "success"。 */
    public String getStatus() {
        return status;
    }

    /** 模型对整篇文本的分类置信度。 */
    public double getSoftmaxConfidence() {
        return softmaxConfidence;
    }

    /** 与分段标签占比相关的整体置信度。 */
    public double getRatioConfidence() {
        return ratioConfidence;
    }

    /**
     * 标签占比，键是字符串数字（"0"/"1"/"2"），全部值相加为 1。
     *
     * <p>实际出现哪几个键取决于本次检测命中了哪些标签，不要假设固定两个键。
     */
    public Map<String, Double> getLabelsRatio() {
        return labelsRatio;
    }

    /** 分段标注，isMerge=false 时为细分段。 */
    public List<SegmentLabel> getSegmentLabels() {
        return segmentLabels;
    }

    /** 上游附加信息，可能为 null。 */
    public String getMsg() {
        return msg;
    }

    /** labelsRatio 里 AI（含疑似）的合计占比；缺失的键按 0 计。 */
    public double getAiRatio() {
        return value("1") + value("2");
    }

    private double value(String key) {
        Double v = labelsRatio.get(key);
        return v == null ? 0.0 : v;
    }

    @Override
    public String toString() {
        return "TextResult{status=" + status + ", softmaxConfidence=" + softmaxConfidence
                + ", ratioConfidence=" + ratioConfidence + ", labelsRatio=" + labelsRatio + "}";
    }
}
