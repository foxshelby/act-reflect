package com.actreflect.shared;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.ZoneId;

/**
 * act-reflect.* 配置。Clock 与展示都从这里取时区，不要在业务代码里写死 Asia/Shanghai。
 */
@ConfigurationProperties(prefix = "act-reflect")
public record AppProperties(
        String zone,
        BigDecimal barbellKg,
        String currency,
        int backupRetentionDays) {

    public ZoneId zoneId() {
        return ZoneId.of(zone == null || zone.isBlank() ? "Asia/Shanghai" : zone);
    }

    public BigDecimal barbell() {
        return barbellKg == null ? BigDecimal.valueOf(20) : barbellKg;
    }
}
