package top.sbnew.aigcdetect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** GET /v1/usage 的一页调用记录。 */
public final class UsagePage {

    private final List<Task> list;
    private final int total;
    private final int limit;
    private final int offset;

    UsagePage(List<Task> list, int total, int limit, int offset) {
        this.list = Collections.unmodifiableList(new ArrayList<Task>(list));
        this.total = total;
        this.limit = limit;
        this.offset = offset;
    }

    static UsagePage fromJson(Object raw) {
        Map<String, Object> map = Json.asObject(raw);
        List<Task> tasks = new ArrayList<Task>();
        for (Object item : Json.asList(map.get("list"))) {
            tasks.add(Task.fromJson(item));
        }
        return new UsagePage(
                tasks,
                Json.getInt(map, "total", 0),
                Json.getInt(map, "limit", 0),
                Json.getInt(map, "offset", 0));
    }

    /** 本页调用记录。 */
    public List<Task> getList() {
        return list;
    }

    /** 总条数；判断有没有下一页不要靠数条数。 */
    public int getTotal() {
        return total;
    }

    /** 本页请求的 limit。 */
    public int getLimit() {
        return limit;
    }

    /** 本页请求的 offset。 */
    public int getOffset() {
        return offset;
    }

    @Override
    public String toString() {
        return "UsagePage{total=" + total + ", limit=" + limit + ", offset=" + offset
                + ", size=" + list.size() + "}";
    }
}
