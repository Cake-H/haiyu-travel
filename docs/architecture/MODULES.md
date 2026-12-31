# 模块与装配

[总览](../../ARCHITECTURE.md) · [分层](LAYERS.md) · [接口](API_BOUNDARIES.md) · [数据](DATA_OWNERSHIP.md)

## 先确认模块是否参与构建

1. [父 POM](../../haiyu-backend/pom.xml) 的有效 `modules` 决定 Maven 聚合构建范围。当前包含 dependencies、framework、server、system、infra、haiyu、haiyu-mini、member、bpm、report、pay、mall。
2. [启动模块](../../haiyu-backend/yudao-server/pom.xml) 声明运行时装配关系。Mall 下接入了 product、promotion、trade、statistics。CRM、ERP、IoT 等保留目录未列入当前父 POM 的有效模块。
3. 核对 Spring 条件装配、配置和环境。类存在或 Maven 能编译都不足以证明功能已经开启。

| 位置 | 主要职责 | 改动前核对 |
| --- | --- | --- |
| [dependencies](../../haiyu-backend/yudao-dependencies/pom.xml) / [framework](../../haiyu-backend/yudao-framework/) | 依赖版本、安全、租户、权限、通用组件 | 变更会波及哪些模块 |
| system / infra / member | 员工、部门、角色、租户、文件、会员 | 有无公开 API 和现成身份模型 |
| bpm / pay / report / mall | 工作流、支付渠道、报表、商品促销和交易 | 业务模块是否已有接口，哪些能力受配置控制 |
| [海域核心](../../haiyu-backend/yudao-module-haiyu/pom.xml) | 管理端和共享租赁业务，直接依赖 trade、report、system 等 | 核心服务、事务、表归属 |
| [海域 Mini](../../haiyu-backend/yudao-module-haiyu-mini/pom.xml) | 依赖海域核心，处理会员端和店铺端请求 | App 契约、账号绑定、任务授权 |

## 按业务定位核心服务

从 [service](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/) 找用例，再对照 [api](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/api/) 和 [DAL](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/dal/)。服务目录与公开 API 的覆盖范围不同。

| 服务目录 | 处理的问题 | 联动范围 |
| --- | --- | --- |
| `store`、`tenant`、`platform` | 门店归属、租户管理、平台运营 | System 的部门与权限，平台代访边界 |
| `customer`、`rental` | 客户身份、报价、库存、预订、改期和到期处理 | 会员、商品、优惠及订单状态 |
| `fulfillment`、`finance` | 合同、交接、收款、退款、结算与对账 | 订单、支付渠道和资金流水 |
| `provider`、`integration` | 服务商账户、渠道调用、回执 | 租户上下文、失败重试与去重 |
| `operations`、`report` | 工作台、运营和经营报表 | 门店可见范围、查询与导出 |

Mini 的 [App 入口](../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/controller/app/mini/) 和 [编排服务](../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/service/mini/) 与核心模块使用相同的 Java 包前缀。判断跨模块依赖时查看文件所属的 Maven 工程。

## 客户端入口

- [管理后台海域页面](../../haiyu-admin-web/src/views/haiyu/)按业务划分，门店看 `store`，经营报表看 `report`，财务相关入口结合当前页面、[业务 API](../../haiyu-admin-web/src/api/haiyu/) 和后端 finance 模块核对。菜单授权还要查 SQL、角色和接口注解。
- [微信小程序页面注册](../../haiyu-miniprogram/miniprogram/app.json) 覆盖顾客与门店工作流。测试入口在 [tests](../../haiyu-miniprogram/tests/)。
- [GoView](../../haiyu-report-goview/src/views/) 包含项目管理、编辑与预览，组件库和 API 由本工程维护。
