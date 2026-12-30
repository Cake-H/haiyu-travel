package cn.iocoder.yudao.module.haiyu.service.finance;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WechatPaymentTimeTest {

    @Test
    void successMayBelongToPreviousUtcMonth() {
        assertEquals(LocalDateTime.of(2026, 1, 31, 16, 30),
                WechatPaymentTime.successUtc(LocalDateTime.of(2026, 2, 1, 0, 30)));
        assertEquals(LocalDateTime.of(2026, 2, 1, 0, 0),
                WechatPaymentTime.successUtc(LocalDateTime.of(2026, 2, 1, 8, 0)));
    }
}
