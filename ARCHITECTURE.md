# 海域出行架构总览

一个 Git 仓库包含三个客户端和一个模块化单体后端。各端独立构建，后端由 [yudao-server](haiyu-backend/yudao-server/pom.xml) 统一启动。
从[协作入口](AGENTS.md)选择工作流。判断依赖是否合法时查[分层规则与修复示例](docs/architecture/LAYERS.md)。

## 主要业务路径

```text
管理后台 ── /admin-api/haiyu/* ─────────→ 海域管理入口 ─────────┐
微信小程序 ─ /app-api/haiyu/mini/* ─────→ Mini 编排 → 海域 API ─┤
                                                             ↓
                                       海域核心服务 → Mapper → MySQL
                                            └→ 芋道业务 API（组织、会员、支付等）
GoView ─── /admin-api/report/go-view/* → 芋道 Report 模块
```

箭头表示主要调用路径。Mini 在支付等场景也会调用芋道公开 API。Redis 支持缓存与短期授权，任务和消息处理按环境启用。

## 业务地图

| 业务 | 主要归属 | 阅读入口 |
| --- | --- | --- |
| 租户、员工、会员与门店 | System / Member 提供身份和组织，海域维护经营范围 | [安全与授权](docs/SECURITY.md) |
| 客户、订单、履约和库存 | 海域 customer、rental、fulfillment | [模块地图](docs/architecture/MODULES.md) |
| 支付、押金、退款、结算 | Pay 管渠道，海域 finance 管业务资金 | [表与写入职责](docs/architecture/DATA_OWNERSHIP.md) |
| 渠道、通知、异步处理 | provider、integration、任务及消息入口 | [可靠性核对](docs/RELIABILITY.md) |
| 经营报表、大屏与多端接入 | 海域 report、芋道 Report 和各自客户端 | [接口边界](docs/architecture/API_BOUNDARIES.md) |

## 变更依据

[技术栈](docs/STACK.md) · [设计取舍](docs/DESIGN.md) · [迁移索引](docs/guides/database-migrations.md) · [验证矩阵](docs/guides/testing.md) · [质量证据](docs/QUALITY_SCORE.md)
