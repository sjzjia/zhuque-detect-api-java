package top.sbnew.aigcdetect;

import java.util.Map;

/**
 * 文本分段检测结果。
 *
 * <p>字段名与接口文档一一对应，没有做任何改名。
 */
public final class SegmentLabel {

    /** 人工 */
    public static final int LABEL_HUMAN = 0;
    /** AI */
    public static final int LABEL_AI = 1;
    /** 疑似 AI */
    public static final int LABEL_SUSPECTED = 2;

    private final String text;
    private final int label;
    private final double conf;
    private final int order;
    private final int[] position;

    public SegmentLabel(String text, int label, double conf, int order, int[] position) {
        this.text = text;
        this.label = label;
        this.conf = conf;
        this.order = order;
        this.position = position == null ? new int[0] : position.clone();
    }

    static SegmentLabel fromJson(Object raw) {
        Map<String, Object> map = Json.asObject(raw);
        int start = 0;
        int length = 0;
        java.util.List<Object> pos = Json.asList(map.get("position"));
        if (!pos.isEmpty() && pos.get(0) instanceof Number) {
            start = ((Number) pos.get(0)).intValue();
        }
        if (pos.size() > 1 && pos.get(1) instanceof Number) {
            length = ((Number) pos.get(1)).intValue();
        }
        return new SegmentLabel(
                Json.getString(map, "text", ""),
                Json.getInt(map, "label", -1),
                Json.getDouble(map, "conf", 0.0),
                Json.getInt(map, "order", 0),
                new int[] {start, length});
    }

    /** 分段原文。 */
    public String getText() {
        return text;
    }

    /** 标签，见 {@link #LABEL_HUMAN} / {@link #LABEL_AI} / {@link #LABEL_SUSPECTED}。 */
    public int getLabel() {
        return label;
    }

    /** 该分段的置信度。 */
    public double getConf() {
        return conf;
    }

    /** 分段序号。 */
    public int getOrder() {
        return order;
    }

    /**
     * 原始 [start, length] 数组。
     *
     * <p>第一项是分段在全文中的起始位置（按 Unicode 字符计），
     * <b>第二项是段长而不是结束下标</b>。
     */
    public int[] getPosition() {
        return position.clone();
    }

    /** 分段在全文中的起始位置（按 Unicode 字符计）。 */
    public int getStart() {
        return position.length > 0 ? position[0] : 0;
    }

    /** 分段长度（不是结束下标）。 */
    public int getLength() {
        return position.length > 1 ? position[1] : 0;
    }

    /** 标签中文名：人工 / AI / 疑似AI；未知标签返回"未知"。 */
    public String getLabelName() {
        switch (label) {
            case LABEL_HUMAN:
                return "人工";
            case LABEL_AI:
                return "AI";
            case LABEL_SUSPECTED:
                return "疑似AI";
            default:
                return "未知";
        }
    }

    @Override
    public String toString() {
        return "SegmentLabel{label=" + label + "(" + getLabelName() + "), conf=" + conf
                + ", position=[" + getStart() + ", " + getLength() + "]}";
    }
}
