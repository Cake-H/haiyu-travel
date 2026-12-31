# 开发环境与启动

以下命令从仓库根目录执行，使用 PowerShell。先选择[目标工程的工具链](../STACK.md)，只准备所需服务。

## 后端与小程序的临时预览

```powershell
java -version
mvn -v
python --version
Get-Command mysql,mysqld,mysqladmin,redis-server,redis-cli
```

确认 `JAVA_HOME` 指向 JDK 17，并与 Maven 输出相符。准备 Python 3、MySQL 8 和 Redis 服务端及客户端。
[预览脚本](../../haiyu-backend/yudao-module-haiyu-mini/scripts/preview.py) 读取当前仓库打包的服务，创建临时依赖和测试会话。

```powershell
mvn -f haiyu-backend/pom.xml -pl :yudao-server -am -DskipTests package
python haiyu-backend/yudao-module-haiyu-mini/scripts/preview.py --check
```

打包会写入构建目录。第一条命令跳过测试，第二条命令完成预览自检后退出。若要联调，去掉 `--check` 重新启动，按脚本提示保持会话。
微信开发者工具导入 `haiyu-miniprogram`，代码根目录为 `miniprogram/`。核对首页查车、登录与订单查询，结束后按脚本提示关闭。
使用临时身份和模拟资料，避免把预览返回的会话信息放进问题记录。详见[小程序说明](../../haiyu-miniprogram/README.md)。

## 管理后台与 GoView

在各自工程目录使用匹配的 pnpm 版本。以下命令假设依赖已按各工程锁文件准备好。

```powershell
# 管理端，使用 pnpm 10.28.0
pnpm --dir haiyu-admin-web dev

# 大屏，另开终端，使用 pnpm 8.15.9
pnpm --dir haiyu-report-goview dev
```

- 首先核对本地代理、接口前缀、租户及已获授权的开发后端。两个前端都需要对应服务和有效身份。
- 独立启动后端前先查[服务配置目录](../../haiyu-backend/yudao-server/src/main/resources/)和[数据库指南](database-migrations.md)，确认实际数据源、缓存和外部通道。临时小程序预览仅提供该路径所需的数据。
- 需要安装依赖时，在对应目录核对安装脚本再运行 `pnpm install --frozen-lockfile`。GoView 的 `postinstall` 包含 Husky 安装，先核对其对根仓库钩子的影响。
- 页面可打开后，分别核对门店列表和大屏项目列表，结合服务端权限判断空数据或拒绝访问的原因。
