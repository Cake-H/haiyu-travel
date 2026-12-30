package cn.iocoder.yudao.module.haiyu.dal.mysql.report;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** 门店自然日对应的 UTC 半开区间。按相邻两个当地零点计算，兼容夏令时。 */
public record StoreBusinessDay(LocalDate day, LocalDateTime start, LocalDateTime end) {

    /** 按相邻两个当地零点转换时间范围，避免固定时长导致跨日偏差。 */
    public static StoreBusinessDay of(LocalDate day, ZoneId zone) {
        return new StoreBusinessDay(day, midnight(day, zone), midnight(day.plusDays(1), zone));
    }

    /** 按门店时区解析当地零点，兼容夏令时。 */
    private static LocalDateTime midnight(LocalDate day, ZoneId zone) {
        return day.atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }
}
