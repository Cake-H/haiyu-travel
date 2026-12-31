# 海域出行项目

在后端和 Web 工程定位已有实现、检查依赖、追踪调用链时优先使用 CodeGraph MCP。两个工程共用项目根目录索引。修改后可用 `codegraph sync .` 增量同步。SQL 数据归属、权限边界及最终行为仍需核对源码和对应测试。

## 工作区

本仓库包含海域租赁后端、管理后台、微信小程序和 GoView 大屏。先读[架构总览](ARCHITECTURE.md)，再按任务打开下表中的资料。
四个工程共享根目录 Git 历史，各自构建。下文路径以仓库根目录为准。

| 任务 | 从这里开始 | 进一步阅读 |
| --- | --- | --- |
| 查模块、决定代码放在哪里 | [后端装配](haiyu-backend/yudao-server/pom.xml) | [模块职责](docs/architecture/MODULES.md) |
| 修改接口或跨端联调 | [管理端 API](haiyu-admin-web/src/api/haiyu/)、[小程序请求](haiyu-miniprogram/miniprogram/lib/api.js) | [接口边界](docs/architecture/API_BOUNDARIES.md) |
| 调整查询、订单、支付 | [核心业务](haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/)、[Mapper XML](haiyu-backend/yudao-module-haiyu/src/main/resources/mapper/) | [数据归属](docs/architecture/DATA_OWNERSHIP.md) |
| 修改权限、身份、凭据 | [门店权限规则](haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/framework/datapermission/) | [安全约定](docs/SECURITY.md) |
| 排查分层测试失败 | [ArchitectureTest](haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/ArchitectureTest.java) | [分层与修复](docs/architecture/LAYERS.md) |
| 开发或验证 | [工具版本](docs/STACK.md) | [启动](docs/guides/setup.md) · [验证矩阵](docs/guides/testing.md) |

## 动手前

1. 从根目录运行 `git status --short --branch`，区分用户已有改动和本次任务范围。
2. 用 CodeGraph 从入口查调用方和被调用方。两个海域模块共用 Java 包前缀，按 Maven 模块和完整路径分辨同名类。
3. 结合 POM、XML、配置、建表或变更脚本及相关测试确认结果。索引缺失或过期时直接查对应源码。
4. 区分当前实现、产品要求和历史方案。出现冲突时列明差异，涉及金额、订单状态或授权语义时先明确预期。

## 后端

- `haiyu-backend/` 使用 JDK 17、Maven 和 Spring Boot。`yudao-server` 是统一启动入口。
- 优先复用芋道公开 API 和已有基础设施，先核对父 POM 是否启用目标模块。见[复用原则](docs/golden-principles/reuse-yudao.md)。
- 管理端走 Controller → Service → Mapper。Mini 负责端侧编排，共享逻辑走业务 API。
- Controller 不直连数据库。DAL 不反向引用海域 Service。Mini 生产代码不依赖核心 MySQL Mapper。
- 禁止从其他业务模块引入 Controller VO。本模块已有请求 VO 复用场景，详见分层文档。
- 海域 Service 方法和 HTTP 路由写清业务语义，路由补 `@Operation`。遵守既有测试，不扩大历史豁免。
- 数据访问沿用 [MyBatis-Plus 与 Mapper](docs/golden-principles/persistence.md)，新 SQL 同步核对[迁移清单](docs/guides/database-migrations.md)。
- 读写都要验证[租户和资源范围](docs/golden-principles/tenant-isolation.md)，权限不足时拒绝或返回空集。
- 订单、库存、支付或退款改动要验证[事务与重复处理](docs/golden-principles/transaction-consistency.md)。

## 客户端

- `haiyu-admin-web/` 使用 Vue 3、TypeScript、Element Plus、pnpm 10。海域页面从 `src/views/haiyu/` 进入。
- 新增管理端请求优先收口到 `src/api/haiyu/`，沿用统一 Axios 封装及权限指令。存量例外见[前端边界](docs/golden-principles/frontend-boundaries.md)。
- `haiyu-miniprogram/` 是微信原生工程。页面放在 `miniprogram/pages/`，在 `app.json` 注册。
- 小程序使用会员会话。门店工作台依赖服务端授权。库存、报价和最终状态以服务端结果为准。
- `haiyu-report-goview/` 使用 Vue 3、Naive UI、pnpm 8。复用本工程的请求、状态和路由配置。
- 分别使用两个前端自己的锁文件、脚本和格式化规则。避免因局部改动重排无关文件。

## 常用验证

从根目录按影响范围选择命令。运行 Maven 前确认 JDK 17，执行前端脚本前核对对应包管理器版本。

```powershell
# 全仓架构 Lint，存量告警，新增越界报错
python tests/architecture/run.py --static --lint

# 海域架构与权限抽查，留意两个测试类是否实际执行
mvn -f haiyu-backend/pom.xml -pl :yudao-module-haiyu -am "-Dtest=ArchitectureTest,Batch2ArchitectureAndSecurityTest" "-Dsurefire.failIfNoSpecifiedTests=false" test

# 管理端
pnpm --dir haiyu-admin-web ts:check
pnpm --dir haiyu-admin-web lint

# 微信小程序
node --test haiyu-miniprogram/tests/*.test.js

# GoView
pnpm --dir haiyu-report-goview lint
```

- 各端 ESLint 配置、存量处理与后端完整架构检查见[架构检查指南](tests/architecture/README.md)。
- MySQL、Redis 相关用例使用[隔离回归流程](docs/guides/testing.md)。单纯打包或历史报告不能证明当前测试通过。
- 仅修改文档时检查相对链接、示例路径、敏感信息和 Git 差异。无需为此启动服务。
- 交付时说明验证范围、结果和未执行项。禁止在示例、日志或提交中暴露真实凭据与个人信息。

## 延伸阅读

- [设计约定](docs/DESIGN.md) · [架构决策](docs/design-docs/index.md) · [产品资料](docs/product-specs/index.md)
- [可靠性](docs/RELIABILITY.md) · [部署核对](docs/guides/deployment.md) · [质量与证据](docs/QUALITY_SCORE.md)
- [复杂任务计划](docs/PLANS.md) · [技术债](docs/exec-plans/tech-debt-tracker.md) · [参考资料与归档](docs/references/index.md)
- 变更模块职责、接口或迁移路径时同步更新对应文档。历史验收资料保留原位。
