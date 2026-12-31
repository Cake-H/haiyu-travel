# 数据归属与写入路径

本文记录代表性写入路径。表名前缀和建表脚本所在目录只能帮助定位。具体归属取决于业务动作、事务入口、实际 SQL 和使用该数据的下游。

| 数据 | 职责与入口 | 核对证据 |
| --- | --- | --- |
| 员工、部门、角色、会员 | System 与 Member 提供身份、权限和组织契约。海域维护经营档案及客户关联 | [门店服务](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/store/StoreServiceImpl.java)、[客户 API](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/api/customer/) |
| `org_store` | 海域 store 服务维护经营信息、租户和组织关联 | [001](../../haiyu-backend/sql/haiyu/001_store.sql)、[StoreMapper](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/dal/mysql/store/StoreMapper.java) |
| `rent_rental_order`、`rent_order_item`、`rent_order_revision` | rental 负责下单、明细、版本及状态变化。收款和履约操作需要与订单状态协调 | [预订 SQL](../../haiyu-backend/yudao-module-haiyu/src/main/resources/mapper/rental/RentalBookingMapper.xml)、[状态 SQL](../../haiyu-backend/yudao-module-haiyu/src/main/resources/mapper/rental/RentalOrderStateMapper.xml) |
| `pay_order`、`pay_refund` | 芋道 Pay 维护渠道单及状态，海域使用公开支付能力查证 | [支付结构](../../haiyu-backend/sql/haiyu/007_pay_schema.sql)、[资金服务](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/finance/RentalPaymentServiceImpl.java) |
| `fin_payment`、`fin_payment_item`、`fin_fund_ledger` | 海域 finance 关联业务订单、分配支付金额并维护业务流水 | [收款 SQL](../../haiyu-backend/yudao-module-haiyu/src/main/resources/mapper/finance/RentalPaymentMapper.xml)、[财务集成测试](../../haiyu-backend/yudao-module-haiyu-mini/src/test/java/cn/iocoder/yudao/module/haiyu/service/mini/rental/FinanceMysqlTest.java) |
| `sys_provider_account`、`fin_recon_followup` | 服务商账户按租户管理，资金对账校验收款账户和证据 | [账户脚本](../../haiyu-backend/sql/haiyu/002_provider.sql)、[对账 SQL](../../haiyu-backend/yudao-module-haiyu/src/main/resources/mapper/finance/ReconciliationMapper.xml)、[跟进表](../../haiyu-backend/sql/haiyu/027_finance_recon_followup.sql) |
| `org_mini_staff`、`rent_mini_reservation` | Mini 的绑定与预约相关结构由 018 引入。后续访问要追到实际核心 API 与 Mapper | [018](../../haiyu-backend/yudao-module-haiyu-mini/sql/018_mini.sql)、[Mini 编排](../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/service/mini/) |
| `report_go_view_project` | 芋道 Report 提供项目读写入口，GoView 是调用端 | [报表结构](../../haiyu-backend/sql/haiyu/011_report_engine_schema.sql)、[项目控制器](../../haiyu-backend/yudao-module-report/src/main/java/cn/iocoder/yudao/module/report/controller/admin/goview/GoViewProjectController.java) |

## 两种容易混淆的范围

- **租户与部门。** `org_store.tenant_id` 约束企业，`org_id` 限定组织。门店查询将两者组合。空部门集不能扩大成全租户范围。
- **支付单与业务单。** 通过支付单 ID、商户单号、租户和金额关联。支付成功、业务流水入账、订单状态变化各有证据，需要分别核对。

## 修改前后的证据

1. 从用例找到写入事务，检查关联的查询、回调、定时任务、导出与历史单兼容。
2. 对照 [基础 SQL](../../haiyu_travel_init.sql) 和[迁移索引](../guides/database-migrations.md)，确认唯一键、金额单位、时间及版本字段。
3. 核对 Mapper 接口、XML、DO 和权限拦截。多表连接时检查相关记录属于同一授权范围。
4. 在隔离环境验证允许访问、拒绝访问、重复请求和事务回滚，记录变化前后的状态与金额。参见[验证矩阵](../guides/testing.md)。
