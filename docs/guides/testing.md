# 按改动选择验证

默认工作目录为仓库根目录。以下命令是可选的验证入口。记录实际执行的命令、环境、结果、跳过项和原因，不能从旧报告推断本次结果。

| 影响范围 | 优先执行 | 核对结果 |
| --- | --- | --- |
| 后端分层、服务签名、权限 | 架构测试和对应领域用例 | 目标类确实被运行，受限依赖及拒绝路径均覆盖 |
| 门店范围、租赁订单、资金 SQL | 隔离回归 | 不可见记录、重复请求、并发、回滚与流水一致 |
| 管理后台 | 类型、Lint、受影响页面联调 | 请求前缀、权限按钮、空结果及拒绝响应 |
| 小程序 | Node 测试，涉及视图时增加微信工具或真机验收 | 页面注册、登录失效、会员和门店操作切换 |
| GoView | 独立 Lint 和构建 | 项目列表、编辑、预览与授权失效 |
| 文档 | Git 差异、相对链接、命令和示例路径 | 保留已有规范，新增文件可从入口找到，不含敏感值 |

## 后端快速检查

```powershell
mvn -f haiyu-backend/pom.xml -pl :yudao-module-haiyu -am "-Dtest=ArchitectureTest,Batch2ArchitectureAndSecurityTest,StoreServiceTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

`-am` 会构建上游模块。允许上游没有匹配测试，因此要确认目标模块 `target/surefire-reports` 中三份报告都在本轮刷新，测试数大于零且无失败、错误或跳过。仅看到 Maven 成功还不够。

- [ArchitectureTest](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/ArchitectureTest.java) 使用 JDK 编译器 API 扫描核心与 Mini 源码，需要完整仓库布局。
- [权限回归](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/Batch2ArchitectureAndSecurityTest.java)覆盖空组织范围、租户拦截与消息处理。
- [门店服务测试](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/service/store/StoreServiceTest.java)检查跨租户访问、部门变更及并发修改。

## 数据库与缓存隔离回归

```powershell
python haiyu-backend/yudao-module-haiyu/scripts/test_refactor.py
```

[回归脚本](../../haiyu-backend/yudao-module-haiyu/scripts/test_refactor.py) 复用[临时 MySQL 脚本](../../haiyu-backend/yudao-module-haiyu-mini/scripts/test_mysql.py)，并创建临时 Redis。准备 JDK 17、Python 3、MySQL 8、Redis 7+ 和完整的 Maven 本地依赖。脚本使用 Maven 离线模式，运行后写入构建产物。
它选择两个海域模块的测试及部分原生回归，检查报告时间戳、执行数和跳过状态。缺依赖或无法创建临时实例时，记录环境阻塞，不要改接共享业务库。

代表性用例包括[门店 MySQL](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/service/store/StoreMysqlTest.java)、[订单边界](../../haiyu-backend/yudao-module-haiyu-mini/src/test/java/cn/iocoder/yudao/module/haiyu/service/mini/rental/MiniOrderBoundaryTest.java)、[资金 MySQL](../../haiyu-backend/yudao-module-haiyu-mini/src/test/java/cn/iocoder/yudao/module/haiyu/service/mini/rental/FinanceMysqlTest.java)和[文件访问授权](../../haiyu-backend/yudao-module-haiyu-mini/src/test/java/cn/iocoder/yudao/module/haiyu/service/mini/fulfillment/MiniFileGrantRedisTest.java)。通知鉴权另见[Mini 支付测试](../../haiyu-backend/yudao-module-haiyu-mini/src/test/java/cn/iocoder/yudao/module/haiyu/controller/app/mini/MiniPaymentControllerSecurityTest.java)。

## 客户端

```powershell
# 管理端，检查脚本可能更新本地缓存
pnpm --dir haiyu-admin-web ts:check
pnpm --dir haiyu-admin-web lint
pnpm --dir haiyu-admin-web build:local

# 小程序，使用默认测试文件隔离
node --test haiyu-miniprogram/tests/*.test.js

# GoView，使用本工程声明的 pnpm
pnpm --dir haiyu-report-goview lint
pnpm --dir haiyu-report-goview build
```

管理端 `lint:eslint`、`lint:style` 和 `lint:format` 会自动修改文件，检查时优先使用 `lint` 或相应的 `:check` 脚本。
GoView 的 `build` 包含类型检查。Node 测试无法覆盖微信原生控件、相机和实际网络条件，涉及这些能力时按[预览流程](setup.md)补验证。

## 文档验收

从 [AGENTS.md](../../AGENTS.md) 和[架构总览](../../ARCHITECTURE.md)进入各主题，检查路径大小写与文件实际位置。运行 `git diff --check` 和 `git status --short --untracked-files=all`。对未跟踪的 Markdown 另查尾随空格、标题与代码围栏。结果记录见[质量证据](../QUALITY_SCORE.md)。
