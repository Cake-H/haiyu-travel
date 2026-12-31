# 订单与资金一致性

由核心服务在事务内核对归属、当前状态及版本。重复通知、重试或并发更新不能让订单推进两次或重复记账。

## 推荐

[订单状态 Mapper](../../haiyu-backend/yudao-module-haiyu/src/main/resources/mapper/rental/RentalOrderStateMapper.xml) 的 `advance` 使用条件更新。以下仅摘取约束结构，实际 SQL 还校验来源、履约条件并记录时间。

```sql
UPDATE rent_rental_order
SET status = #{next}, row_version = row_version + 1
WHERE tenant_id = #{tenant} AND id = #{orderId}
  AND status = #{before} AND row_version = #{version}
  AND is_deleted = 0
```

未命中时结合最新状态区分重复执行、并发冲突与无权操作。保留服务原有错误和回滚语义。

## 避免

```sql
-- 反例，迟到的请求可以覆盖后续状态
UPDATE rent_rental_order SET status = #{next} WHERE id = #{orderId}
```

## 收款回查

[支付同步事务](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/finance/RentalPaymentServiceImpl.java) 使用租户、支付 ID 和商户单号定位业务单。
锁定订单及收款记录后回查 Pay，核实关联与金额。通知只提供定位线索。
支付成功页不能触发客户端直接更改订单状态。

## 回归场景

- 首次成功、重复通知、商户单号或金额不一致、取消与支付竞争。
- 事务中途失败时，检查订单、库存、资金流水是否一起回到允许的状态。
- 对照[一致性测试](../../haiyu-backend/yudao-module-haiyu-mini/src/test/java/cn/iocoder/yudao/module/haiyu/service/mini/rental/RentalConsistencyMysqlTest.java)、[订单边界测试](../../haiyu-backend/yudao-module-haiyu-mini/src/test/java/cn/iocoder/yudao/module/haiyu/service/mini/rental/MiniOrderBoundaryTest.java)和[可靠性指南](../RELIABILITY.md)。
