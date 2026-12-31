# SQL 来源与迁移核对

[基础脚本](../../haiyu_travel_init.sql) 包含建库与选库语句。[后端 SQL](../../haiyu-backend/sql/haiyu/) 与 [Mini SQL](../../haiyu-backend/yudao-module-haiyu-mini/sql/) 共同组成编号序列。本页按文件编号索引，具体环境的执行顺序须结合已有结构和各脚本前置条件确认。

| 编号 | 目录 | 业务内容 |
| --- | --- | --- |
| 001–006 | 后端 SQL | 门店、服务商、平台、凭据版本、授权、门店运营 |
| 007–008 | 后端 SQL | 原生 Pay 结构及海域支付权限 |
| 009–013 | 后端 SQL | 经营报表、报表授权、引擎结构和共享菜单 |
| 014–017 | 后端 SQL | 原生商品交易结构、租赁关联、菜单和授权 |
| 018–022 | Mini SQL | 小程序绑定与预订、端侧服务、第三方集成、回执、审核菜单 |
| 023–025 | 后端 SQL | 工作台工单、财务权限、门店资金报表 |
| 026–029 | 后端 SQL | 到期重试、对账跟进、证据金额、对账查询索引 |

`bind_staff.example.sql` 是示例。核心模块另有[种子数据](../../haiyu-backend/yudao-module-haiyu/src/main/resources/haiyu/seed/)。原生芋道基础表需结合[对应数据库目录](../../haiyu-backend/sql/mysql/)核对。不要把所有 SQL 文件按目录顺序批量执行。

## 准备变更

1. 确认目标实例和选库语句，记录当前结构、已执行版本、数据量、备份及恢复方式。先排除选错环境。
2. 对照[数据归属](../architecture/DATA_OWNERSHIP.md)、Mapper 和现有索引。检查重复建表、条件 DDL、数据回填、菜单授权及对旧版本的影响。
3. 新编号先查两个目录是否已占用。说明依赖、预期变化、可否重复执行、回滚或前向修复方式。不要仅凭文件名推断已执行。
4. 在隔离库验证空库或目标版本升级路径，核对结构、原数据、唯一键、权限及业务回归。高风险变更另做恢复演练。

## 只读核对编号

```powershell
Get-ChildItem haiyu-backend/sql/haiyu,haiyu-backend/yudao-module-haiyu-mini/sql -Filter '*.sql' |
  Where-Object { $_.Name -match '^[0-9]{3}_' } |
  Sort-Object Name | Select-Object Name,DirectoryName
```

[隔离脚本](../../haiyu-backend/yudao-module-haiyu-mini/scripts/test_mysql.py) 的 `prepare` 使用基础 SQL、007、014 的部分建表片段、018–021 和 026–029，并重复部分迁移验证可重入性。它没有覆盖全量菜单、授权及生产升级路径。当前按显式脚本核对，未确认有覆盖全序列的自动迁移器。
