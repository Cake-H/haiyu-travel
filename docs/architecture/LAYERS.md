# 依赖方向与修复指南

[模块定位](MODULES.md) · [接口调用](API_BOUNDARIES.md) · [数据归属](DATA_OWNERSHIP.md) · [运行验证](../guides/testing.md)

本文区分**自动检查**、**现有实现**和**演进建议**。自动检查范围以当前测试代码为准。图中箭头表示调用方向，Java 接口由实现类实现。

## 后端

```text
controller/admin → service 接口 → service 实现 → dal/mysql → DO 或查询投影
controller/app   → service/mini → 核心 api → 核心服务实现 ↗
job / mq         → 业务处理入口 → 核心服务或公开 API
```

| 层 | 职责 | 合理依赖 |
| --- | --- | --- |
| controller | 路由、校验、权限、响应映射 | 本模块服务、公开 API、VO、通用响应 |
| api | 跨模块契约 | 必需参数、DTO、稳定的返回模型 |
| service | 身份及资源核对、领域规则、事务 | Mapper、公开 API、规则对象、转换工具 |
| dal/mysql | 查询、持久化、锁与条件更新 | DO、投影、MyBatis-Plus、Mapper XML |
| convert / enums | 复杂转换、业务枚举和错误码 | 对应模型或基础类型 |
| framework | 注册安全、限流、数据权限等规则 | 框架扩展点、必要的业务契约 |
| job / mq | 定时触发、租户上下文、消息处理 | 业务服务、事件处理接口 |

**现有实现。** [StoreServiceImpl](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/store/StoreServiceImpl.java) 和 [StoreMapper](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/dal/mysql/store/StoreMapper.java) 接受本模块 `StorePageReqVO`。保留这种芋道风格的查询参数。跨业务模块共享数据时独立定义 API 契约。Mini 收款时组合海域的身份、商户 API 和芋道的支付、社交 API。

## 自动检查与修复

[ArchitectureTest](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/ArchitectureTest.java) 读取两个海域模块的源码，结合 Java 语法树、导入及文本匹配执行检查。生产代码和测试代码的扫描范围有差别。下表列出常见失败。

| 触发条件 | 修复路径 |
| --- | --- |
| Controller 引用 MySQL DAL、JdbcTemplate 或自行创建 ObjectMapper | 业务操作移至 Service，序列化沿用框架组件 |
| DAL 引入海域 Service | Mapper 返回数据或投影，由 Service 做业务判断 |
| Mini 生产代码引用海域 MySQL Mapper | 在核心模块补齐业务 API，Mini 只传递所需参数 |
| Mini 的 Service 放到 `service/mini/` 之外 | 移回端侧编排目录，复用逻辑放到核心服务 |
| Mini 财务编排依赖 Pay 内部实现或海域核心 Service | 使用 Pay API 和海域 finance API，按契约补测试 |
| 引用其他业务模块的 Controller VO 或受限的内部 Service | 采用对应模块公开 API 和 DTO |
| 路由缺 `@Operation`，Service 方法或路由缺有效文档注释 | 写明动作、作用范围和关键业务条件，包含私有辅助方法 |
| 新增直接 JDBC 调用或放宽租户、数据权限 | 回到受约束的 Mapper 和权限规则，验证越权被拒绝 |
| Mapper 名称与原生注入点冲突 | 给 Mapper 使用领域明确的名称，核对资源注入和启动验证 |
| 原生 Report 依赖海域平台专有配置 | 将配置判断留在海域侧，使用扩展接口接入 |

直接持久化限制分为[文件预算](../../haiyu-backend/yudao-module-haiyu/src/test/resources/phase02/legacy.properties)和[调用登记](../../haiyu-backend/yudao-module-haiyu/src/test/resources/phase02/legacy-calls.properties)。初始化时两者均无有效条目。不要通过新增豁免使测试通过。平台概览的权限特殊处理仅限测试指定文件和额度。

另查 [Batch2ArchitectureAndSecurityTest](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/Batch2ArchitectureAndSecurityTest.java) 对空授权范围、租户拦截、服务商权限和消息上下文的验证。测试存在不代表每次推送都会执行。

## 三个客户端

| 工程 | 当前路径 | 新增代码建议 |
| --- | --- | --- |
| 管理后台 | 页面 → 业务 API 或请求封装 → 后端 | 优先复用 `src/api/haiyu/`，公共组件与工具避免感知页面特有业务 |
| 小程序 | pages / components → lib → 微信能力或 App 接口 | 登录失效、上传、令牌和租户头集中维护，金额与状态由服务端裁定 |
| GoView | views / hooks → api/path → http / axios | 复用大屏自身的路由、授权、请求与状态管理 |

管理端[门店页](../../haiyu-admin-web/src/views/haiyu/store/index.vue)通过 API 层请求，[运营页](../../haiyu-admin-web/src/views/haiyu/operations/index.vue)等仍有直接引用统一请求封装的代码。已登记的直接引用只告警，新增同类依赖会触发架构 Lint 错误。

## 新增依赖和存量依赖

根目录执行 `python tests/architecture/run.py --static --lint` 检查四个工程。使用 [Phase 3 基线](../../tests/architecture/known-violations.json)逐条匹配，文件名和导入目标相同也只允许一次存量匹配。强制规则不接受豁免。

- Mini 非财务模块继续使用已登记的服务商实现或辅助校验时告警。新增依赖优先抽取业务 API 或公共校验。Mini 财务模块对内部服务的禁止规则继续生效。
- 两套 Web 新增 API 不应从视图目录导入常量或类型。把共有定义放到与页面解耦的模块。页面通过各自的业务 API 请求，保留 Axios 类型和取消判断。
- 小程序页面调用 `lib/api.js`，该适配层统一维护请求、文件传输、租户和会话。公共库不反向导入页面。
- 修复后同步删除对应基线项，复跑[架构 Lint 与后端验证](../../tests/architecture/README.md)。日常 ESLint 与全仓扫描互补，单次编辑器检查不能证明跨工程基线未扩张。

## 排查顺序

1. 从失败信息定位具体文件、方法和触发的测试断言，区分生产依赖与测试夹具。
2. 用 CodeGraph 查入口与影响范围，再核对实际 import、Mapper XML、DDL 或接口配置。
3. 将逻辑移到承担该职责的层，保留原接口语义，并补充对应的行为测试。
4. 执行[验证矩阵](../guides/testing.md)中受影响的检查，确认报告为本轮生成。
