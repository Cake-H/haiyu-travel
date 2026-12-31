# 核心工程约定

| 约定 | 落到代码时 | 示例与验证 |
| --- | --- | --- |
| 复用已具备的能力 | 先核对芋道和海域公开 API，避免复制身份、支付和权限逻辑 | [模块复用](../golden-principles/reuse-yudao.md) |
| 访问范围可证明 | 同时核对用户、租户、组织和目标资源，验证未授权路径 | [门店隔离](../golden-principles/tenant-isolation.md) |
| 数据读写可追溯 | 从用例追到 Mapper、SQL、表、约束和测试 | [持久化](../golden-principles/persistence.md) |
| 交易结果可复核 | 分别确认外部结果、本地状态与资金流水，验证幂等和回滚 | [交易一致性](../golden-principles/transaction-consistency.md) |
| 端侧表达一致的业务含义 | 复用端内请求封装，由服务端确认最终金额与状态 | [客户端边界](../golden-principles/frontend-boundaries.md) |

原有自动检查范围见[分层文档](../architecture/LAYERS.md)。例外要写清业务原因、范围和验证依据，不能扩大现有测试豁免。
