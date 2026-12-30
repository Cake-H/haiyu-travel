package cn.iocoder.yudao.module.haiyu.service.finance;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** 原生微信 Pay 返回无偏移的渠道当地成功时间，经营账统一存 UTC。 */
final class WechatPaymentTime {

    private static final ZoneOffset CHANNEL_OFFSET = ZoneOffset.ofHours(8);

    private WechatPaymentTime() {
    }

    /** 仅用于已校验 wx_lite 的支付、退款成功时间，不能用于 Pay 本机生成的截止时间。 */
    static LocalDateTime successUtc(LocalDateTime successTime) {
        return successTime.atOffset(CHANNEL_OFFSET).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }
}
