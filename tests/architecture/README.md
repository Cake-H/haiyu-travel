# 海域出行跨工程架构检查

依据 [AGENTS.md](../../AGENTS.md) 和[分层指南](../../docs/architecture/LAYERS.md)。本目录提供本地测试，未启用 CI 或 Git 钩子。

## Phase 4 架构 Lint

在仓库根目录运行以下命令。先按[工具链](../../docs/STACK.md)准备管理端依赖，运行完整自测还需要 GoView 的独立依赖。所有示例都不自动修复源码。

```powershell
# 四个工程的架构扫描，存量依赖逐条告警，新增越界返回非零
python tests/architecture/run.py --static --lint

# 再运行后端 JUnit 架构与权限检查，使用已有 Maven 缓存
python tests/architecture/run.py --offline --lint

# 规则自测，通过内存样例调用各端真实 ESLint 配置
node --test tests/architecture/boundary.test.cjs tests/architecture/lint.test.cjs
```

统一命令使用共享静态扫描器，不会替代各工程的原生 ESLint 全量检查。单独运行某一端时，在对应目录执行下表命令。

| 目录 | 检查命令 | 范围 |
| --- | --- | --- |
| `haiyu-admin-web` | `pnpm lint:eslint:check` | [ESLint 10](../../haiyu-admin-web/eslint.config.mjs) 保留原有 Vue、TS、UnoCSS 规则，叠加跨工程导入、API 反向依赖页面、海域页面直连请求封装和 Axios 检查 |
| `haiyu-report-goview` | `pnpm lint` | [ESLint 8](../../haiyu-report-goview/.eslintrc.cjs) 使用原生导入和语法限制，保留类型及 isCancel 辅助导入。CommonJS 配置使用 .cjs 以兼容 ESM 包 |
| `haiyu-miniprogram` | `node ../haiyu-admin-web/node_modules/eslint/bin/eslint.js --no-cache miniprogram` | [小程序配置](../../haiyu-miniprogram/eslint.config.mjs) 复用管理端 ESLint，检查跨工程引用、lib 反向引用页面以及请求库之外直接访问微信网络方法 |

Java 沿用 [Phase 3 导入检查](boundary.cjs)及已有 ArchitectureTest。新增的直接导入提示提供文件、行号及修复建议。涉及 SQL、注释、事务和权限时仍需运行含 Maven 的完整检查。未引入新的 Java 构建插件。

### 如何判读

- `WARN` 或 `haiyu/legacy` 表示[已登记依赖](known-violations.json)。初始化时 Mini 后端 19 条、管理端 5 条。ESLint 与统一检查对同一依赖的提示只算一次。
- 以文件和导入目标匹配，同时核对规则及两端分层。首次匹配只告警。同文件第二次导入、替换目标或移动到其他文件都重新判定。行号变化不影响匹配。
- `--lint` 会拒绝新增受限依赖和强制违规。已修复的依赖应同步删除登记，避免过期条目。原生扩展点仍单独核查。其他已有 Lint 规则保留原有严重级别。
- 不带 `--lint` 的 Phase 3 命令保留原有行为。首次基线进入 Git 前无法做历史扩张检查，详见下文。当前没有自动提交或推送拦截。

本轮验证通过 16 项规则自测和 20 项后端测试。管理端全量 ESLint 检出 5 条架构告警和 1 条既有格式告警。小程序检查通过。GoView 原有 12 条错误仍在，架构规则未增加错误。复测以当前工作区输出为准。

## 首次扫描

范围为根仓库 `a62328d7` 上的工作区，包含当时未提交和未跟踪的源码。单独检出该提交可能得到不同结果。

| 工程 | Java、JS、TS、Vue 文件 | 静态引用 | 强制违规 | 建议收敛 |
| --- | ---: | ---: | ---: | ---: |
| 后端，含保留模块和工具代码 | 9,076 | 106,028 | 0 | 19 |
| 管理端 | 3,315 | 12,724 | 0 | 5 |
| 微信小程序 | 35 | 88 | 0 | 0 |
| GoView | 737 | 2,878 | 0 | 0 |
| 合计 | 13,163 | 121,718 | 0 | 24 |

另用 AST 盘点了 10 个后端 Python 工具文件的 88 条导入语句，工具脚本只检查语法和导入数量。微信网络调用单独检测，不计入静态引用数。
[明细](known-violations.json)中的 24 条依赖分布在 19 个文件，记录初始行号、目标、方向和原因。它们是建议收敛项，未违反已执行的 JUnit 强制断言。

## 实施建议

1. **抽取常量。** [PPT 接口](../../haiyu-admin-web/src/api/ai1/creation/ppt/index.ts) 第 2 行和[写作接口](../../haiyu-admin-web/src/api/ai1/creation/write/index.ts) 第 5 行从视图目录导入枚举。可在维护原生 AI 模块时移入共享常量目录，保持枚举值和请求类型兼容。
2. **按页面迁移请求。** [运营](../../haiyu-admin-web/src/views/haiyu/operations/index.vue)第 171 行、[平台](../../haiyu-admin-web/src/views/haiyu/platform/index.vue)第 73 行、[服务商](../../haiyu-admin-web/src/views/haiyu/provider/index.vue)第 180 行直接使用统一 Axios 封装。先查[现有 API](../../haiyu-admin-web/src/api/haiyu/)，仅提取缺少的方法，复测参数、权限与错误处理。这三处依赖本身不能证明存在鉴权问题。
3. **分离 Mini 校验和渠道能力。** 14 个文件有 19 条引用，包括 ProviderRuntime 11 条、RentalCatalog.require 6 条、TenantSmsClientFactory 和 ProviderConnectionCheck 各 1 条。先提取公共校验，再按调用方实际需要拆分服务商接口，测试账号切换、租户归属和渠道回执。Mini 财务编排仍受现有强制规则约束。
4. **保留必要的原生扩展。** ProviderPayConfig、ProviderRuntime 和 RentalCatalog 分别实现 TenantPayConfig、TenantMiniClient 和 TradeOrderHandler。6 条原生 Service 或 DAL 引用涉及接口和签名参数，单列核查。后续新增同类依赖要确认是否确为扩展契约。[打印页](../../haiyu-admin-web/src/views/report/ajreport/print/components/BizPrintDialog.vue)仅导入 Axios 的 isCancel，不计为自建请求客户端。

## 如何复跑

从根目录执行。需要 Git、Python 3.9+、Node 和已安装的[管理端依赖](../../haiyu-admin-web/package.json)。扫描器复用管理端 TypeScript 及 Vue SFC 编译器，完整验证另需 Maven 与 JDK 17。

```powershell
# 查看存量位置及原生接口核查项
python tests/architecture/run.py --static --list

# 检查器正反例
node --test tests/architecture/boundary.test.cjs

# 包含 Maven 的完整检查，使用本地依赖缓存
python tests/architecture/run.py --offline --strict-review
```

仅静态扫描不会运行后端断言。若本机缺少 Maven 缓存，在有正常依赖源的环境中去掉 `--offline`。完整运行会生成构建产物及 Surefire 报告。

[统一入口](run.py) 复用 [ArchitectureTest](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/ArchitectureTest.java) 和 Batch2ArchitectureAndSecurityTest。工作区存在 Batch3FeatureAndSecurityTest 时一起运行。逐份检查报告更新时间、类名、测试数、失败、错误和跳过数。首次完整验证三组各通过 7、8、5 项。未执行真实数据库迁移、支付或渠道联调。

## 判定规则

- **强制失败**。沿用 JUnit 对 Controller、DAL、Mini 财务、跨域 Mapper、关键表写入、直接数据库访问、权限和文档的检查。补充跨工程源码引用、原生模块反向依赖海域、核心反向依赖 Mini、海域 API 引用内部实现，以及小程序 lib 反向引用页面的检查。强制项不接受基线豁免。
- **建议收敛**。Mini 非财务代码引用核心 Service 包、两套 Web 的 API 引用视图、管理端海域页面直接引用请求封装、视图直接引入 Axios、小程序绕过请求库直接调用微信网络接口。新增项默认报告，使用 `--strict-review` 时新增项令检查失败。
- **人工核查**。海域对其他芋道模块 service、dal 或 controller 包的引用以 inspect 列示。确认所需的扩展类型，避免仅凭导入判定跨域写表。
- **基线只减不增**。以文件与导入目标组合为键，移动行号不影响结果。修复后同步删除登记。重复、失效或相对参照版本扩张的记录会报错，工具不会自动重写基线。
- **参照版本**。默认使用 HEAD。可用环境变量 `HARNESS_BASE` 指定可信的合并基准提交。首次基线尚未提交时只能核对当前清单与真实依赖，无法验证历史增量。跨提交比较应选已含基线的参照版本。

## 覆盖范围

[扫描器](boundary.cjs) 通过 Git 枚举四个工程已跟踪和未忽略的新文件，按当前内容读取。Java 导入扫描包含静态导入和通配符并剔除注释及字面量。Java 生产代码按模块判断，保留测试夹具、同模块 VO 和启动装配的使用场景。

Vue 提取 script 和 script setup。JS/TS 通过语法树检查导入、类型引用、再导出、字符串字面量形式的 require 和动态 import，支持常用别名及相对路径。脚本解析失败会返回非零。

静态检查无法解析所有运行时拼接路径、反射、自动注册或自定义构建别名。Java 导入匹配不能替代编译。微信模板与组件 JSON、迁移执行、HTTP 契约和实际授权行为需按[验证指南](../../docs/guides/testing.md)另行核实。
