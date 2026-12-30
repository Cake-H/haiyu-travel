package cn.iocoder.yudao.module.haiyu.enums;

import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.common.exception.ErrorCode;

/** 海域门店、平台、财务与经营报表的稳定错误码。 */
public interface ErrorCodeConstants {

    ErrorCode STORE_NOT_FOUND = new ErrorCode(1_091_001_001, "门店不存在或无权访问");
    ErrorCode STORE_CODE_DUPLICATE = new ErrorCode(1_091_001_002, "门店编码已存在");
    ErrorCode STORE_TIME_ZONE_INVALID = new ErrorCode(1_091_001_003, "请选择有效的 IANA 时区");
    ErrorCode STORE_UPDATE_CONFLICT = new ErrorCode(1_091_001_004, "门店已合并或状态已变更，请刷新后重试");
    ErrorCode PLATFORM_TENANT_NOT_FOUND = new ErrorCode(1_091_002_009, "租户不存在");
    ErrorCode REFUND_EVIDENCE_INVALID = new ErrorCode(1_091_004_001, "退款与原支付或渠道证据不一致，请人工核对");
    ErrorCode REFUND_REVIEW_REQUIRED = new ErrorCode(1_091_004_002, "退款未完成双人复核或分项余额不足");
    ErrorCode REFUND_PENDING = new ErrorCode(1_091_004_003, "退款结果待核对，请勿重复发起");
    ErrorCode RECONCILIATION_DAY_OPEN = new ErrorCode(1_091_004_004, "只能导入已结束的 UTC 账单日");
    ErrorCode APPROVAL_ACCESS_REVOKED = new ErrorCode(1_091_004_005, "审批权限已失效");
    ErrorCode REFUND_ACCOUNT_INVALID = new ErrorCode(1_091_004_006, "退款分项科目与押金归属不符");
    ErrorCode SETTLEMENT_RATE_MISSING = new ErrorCode(1_091_004_007, "缺少历史费率版本，请核对");

    // 既有客户端按 400 处理原财务校验失败，保持原错误码与逐项提示。
    ErrorCode FINANCE_REQUEST_INVALID = new ErrorCode(GlobalErrorCodeConstants.BAD_REQUEST.getCode(), "{}");
    ErrorCode CUSTOMER_REQUEST_INVALID = new ErrorCode(GlobalErrorCodeConstants.BAD_REQUEST.getCode(), "{}");
    ErrorCode REPORT_CURRENCY_INVALID = new ErrorCode(1_091_003_002, "所选日期包含非人民币订单，无法汇总人民币应付金额");
    ErrorCode REPORT_LEDGER_INVALID = new ErrorCode(1_091_003_003, "存在异常科目或冲正流水，请先核账");
    ErrorCode REPORT_PAYMENT_TIME_MISSING = new ErrorCode(1_091_003_004, "存在无成功时间的收退款记录，请先核账");
    ErrorCode REPORT_RANGE_INVALID = new ErrorCode(1_091_003_001, "请选择连续且不超过 31 天的统计范围");

    // 租赁域（1_091_005_xxx）
    ErrorCode RENTAL_ORDER_NOT_FOUND = new ErrorCode(1_091_005_001, "订单不存在或无权操作");
    ErrorCode RENTAL_STOCK_CONFLICT = new ErrorCode(1_091_005_002, "所选租期车辆已被占用或库存未开放");
    ErrorCode RENTAL_QUOTE_INVALID = new ErrorCode(1_091_005_003, "报价不存在或已过期，请重新试算");
    ErrorCode RENTAL_CHANGE_CONFLICT = new ErrorCode(1_091_005_004, "订单存在未完成变更或版本已变化");

    // 履约域（1_091_006_xxx）
    ErrorCode FULFILLMENT_TASK_CONFLICT = new ErrorCode(1_091_006_001, "履约任务状态已变更或无权操作");
    ErrorCode FULFILLMENT_HANDOVER_INVALID = new ErrorCode(1_091_006_002, "交接码过期、已用或与任务不匹配");
    ErrorCode FULFILLMENT_EVIDENCE_INVALID = new ErrorCode(1_091_006_003, "履约凭证缺失、重复或校验失败");

    // 客户域（1_091_007_xxx）
    ErrorCode CUSTOMER_DRIVER_RESTRICTED = new ErrorCode(1_091_007_001, "暂不满足租车资质条件，请联系客服");
    ErrorCode CUSTOMER_PRIVACY_ERROR = new ErrorCode(1_091_007_002, "客户敏感信息校验失败");

    // 三方集成域（1_091_008_xxx）
    ErrorCode INTEGRATION_WECHAT_BINDING_FAILED = new ErrorCode(1_091_008_001, "微信身份绑定保存失败，请重试");
    ErrorCode INTEGRATION_PROVIDER_QUOTA_EXCEEDED = new ErrorCode(1_091_008_002, "服务未授权或今日调用额度已用完");
    ErrorCode INTEGRATION_RECEIPT_INVALID = new ErrorCode(1_091_008_003, "渠道回执校验失败或状态冲突");
}
