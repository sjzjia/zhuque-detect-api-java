package top.sbnew.aigcdetect;

import java.util.Map;

/** 计价规则，来自 GET /v1/pricing。 */
public final class PricingRule {

    private final String provider;
    private final String chargeMode;
    private final int unitSize;
    private final String unitPrice;
    private final String minCharge;
    private final int enabled;
    private final String updatedAt;

    PricingRule(String provider, String chargeMode, int unitSize, String unitPrice,
                String minCharge, int enabled, String updatedAt) {
        this.provider = provider;
        this.chargeMode = chargeMode;
        this.unitSize = unitSize;
        this.unitPrice = unitPrice;
        this.minCharge = minCharge;
        this.enabled = enabled;
        this.updatedAt = updatedAt;
    }

    static PricingRule fromJson(Object raw) {
        Map<String, Object> map = Json.asObject(raw);
        return new PricingRule(
                Json.getString(map, "provider", ""),
                Json.getString(map, "charge_mode", ""),
                Json.getInt(map, "unit_size", 0),
                Json.getString(map, "unit_price", ""),
                Json.getString(map, "min_charge", ""),
                Json.getInt(map, "enabled", 0),
                Json.getString(map, "updated_at"));
    }

    public String getProvider() {
        return provider;
    }

    /** per_unit（按量：每 unitSize 个字符/张收 unitPrice）或 per_call（按次）。 */
    public String getChargeMode() {
        return chargeMode;
    }

    public int getUnitSize() {
        return unitSize;
    }

    /** 单价（元），十进制字符串。 */
    public String getUnitPrice() {
        return unitPrice;
    }

    /** 保底价（元），十进制字符串；实际扣费 max(minCharge, 应收)。 */
    public String getMinCharge() {
        return minCharge;
    }

    /** 1 启用 / 0 停用。 */
    public int getEnabled() {
        return enabled;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public String toString() {
        return "PricingRule{provider=" + provider + ", chargeMode=" + chargeMode
                + ", unitPrice=" + unitPrice + ", minCharge=" + minCharge + "}";
    }
}
