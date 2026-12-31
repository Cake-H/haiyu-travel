# 运行可靠性与恢复核对

本页记录可定位的恢复入口和建议观察项。实际启用状态取决于部署配置。仓库中的监控依赖不能证明采集、告警或外部渠道已上线。

| 场景 | 入口 | 验证恢复的证据 |
| --- | --- | --- |
| 支付通知迟到、状态不一致 | [支付恢复任务](../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/job/finance/PaymentRecoveryJob.java)、[收款同步](../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/finance/RentalPaymentServiceImpl.java) | 渠道状态、业务收款、订单和流水相符，重复处理无二次入账 |
| 订单到期处理失败 | [到期服务](../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/rental/RentalExpiryService.java)、[重试表](../haiyu-backend/sql/haiyu/026_rental_expiry_retry.sql) | 到期订单、占用库存、重试记录与最终状态一致 |
| 消息投递中断 | [发件箱任务](../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/job/integration/ReceiptOutboxJob.java)、[消息消费](../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/mq/integration/RocketReceiptEventConsumer.java) | 租户正确，回执状态可追溯，重投后无重复业务副作用 |
| 合同分发或证据备份异常 | [履约任务](../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/job/fulfillment/) | 区分渠道已受理、结果未知和明确失败，核对备份可读性 |
| 经营报表与资金数据偏差 | [对账服务目录](../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/finance/)、[对账查询](../haiyu-backend/yudao-module-haiyu/src/main/resources/mapper/finance/ReconciliationMapper.xml) | 日期、时区、门店与支付渠道口径一致，差异记录有处理依据 |

## 排查与恢复

1. 记录脱敏业务标识、租户范围、版本、时间窗口和操作顺序。先确认服务和异步处理是否启用。
2. 只读对照订单状态、支付回查、库存、流水与任务执行记录。对结果未知的渠道请求优先查证，避免重复扣款或重复履约。
3. 在隔离环境复现重复提交、并发与中断恢复，选择已有的幂等处理路径。涉及资金和外部副作用时单独确认补偿范围。
4. 恢复后复核业务终态、积压和重复数，补充[回归用例](guides/testing.md)及[复盘](PLANS.md)。

## 建议观察项

[启动模块](../haiyu-backend/yudao-server/pom.xml) 声明 Actuator 和 Prometheus 相关依赖。可优先关注请求失败率和延迟、最老待处理事件的等待时间、到期重试、未闭环对账差异及备份恢复验证。
服务目标、错误预算、告警阈值、备份周期和恢复时间尚需结合真实环境确认。
