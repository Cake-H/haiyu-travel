# 海域出行 Flyway 统一版本迁移目录

本目录合并了原分散在 `haiyu-backend/sql/haiyu/`（`001`–`017`、`023`–`030`）与 `haiyu-backend/yudao-module-haiyu-mini/sql/`（`018`–`022`）的全部 30 个有序增量迁移脚本，统一按 Flyway `V{版本号}__{描述}.sql` 命名规范管理。

## 一、存量库与全新库迁移流程

1. **全新库初始化**：
   - 先执行芋道基线 `haiyu-backend/sql/mysql/ruoyi-vue-pro.sql` 与海域全量建表脚本 `haiyu_travel_init.sql`（注意：如需为特定租户灌入默认配置与字典，须先显式 `SET @haiyu_seed_tenant_id = <业务租户ID>;`，已取消隐式回退租户 `1`）。
   - 执行 Flyway 迁移 `V001` ~ `V030`（或使用 Flyway Maven 插件 `mvn -f haiyu-backend/pom.xml org.flywaydb:flyway-maven-plugin:10.20.1:migrate`）。
2. **已有存量库（已完成 001–029 手工执行）**：
   - 已在 `application.yaml` 预置 `baseline-on-migrate: true`、`baseline-version: 29`、`table: haiyu_flyway_schema_history`。
   - 仅需执行 `V030__batch3_governance_and_menus.sql` 即可幂等补齐 7 张表缺失的 `is_deleted` 列、对齐状态 5 字典、注册第 3 批新增 Web 菜单并隐藏一期无关上游目录。

## 二、数据库表职责归属收敛说明（B3-4）

| 涉及表 | 归属与治理结论 |
|---|---|
| `sys_mini_wechat_binding` / `system_social_user` / `cust_social_identity` | **职责边界明确**：`sys_mini_wechat_binding` 为一期租户级小程序 OpenID 绑定唯一权威表；`system_social_user` 仅承载芋道原生 OAuth 登录映射；`cust_social_identity` 保留为二期多渠道 CRM 社交身份归档表。 |
| `org_data_grant` | **标记历史预留/废弃**：一期门店数据范围统一由 `StoreDataPermissionRule` + 芋道部门数据权限管控，业务代码不再读写本表。 |
| `sys_status_dictionary` | **静态展示参考字典**：运行态状态流转以 `cn.iocoder.yudao.module.haiyu.enums.*` 为唯一权威，已将 `rent_order=5`（待还车验收）与 `fleet_vehicle=5`（调拨中）同步对齐。 |
| `org_mini_staff`、`rent_mini_reservation`、`sys_mini_wechat_binding`、`sys_provider_audit`、`sys_provider_dispatch`、`sys_channel_receipt`、`sys_review_record` | 已在 `V030` 通过幂等存储过程统一补齐 `is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0` 列。 |
