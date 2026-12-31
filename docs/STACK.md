# 工具链与版本依据

同一个 Git 仓库中有两个独立的 pnpm 工程，分别选择版本、安装依赖和构建。本文列出初始化时的声明值，升级时以链接中的清单和锁文件为准。

| 工程 | 运行与构建 | 主要依赖和规范 | 依据 |
| --- | --- | --- | --- |
| 后端 | JDK 17、Maven、Spring Boot 3.5.16 | MyBatis-Plus 3.5.18.1、Spring Security、JUnit 5、Surefire | [父 POM](../haiyu-backend/pom.xml)、[依赖管理](../haiyu-backend/yudao-dependencies/pom.xml) |
| 管理后台 | Node `^22.22.1 \|\| >=24.11.0`、pnpm 10.28.0、Vite 8 | Vue 3、TypeScript 6、Element Plus、Pinia、UnoCSS | [脚本和引擎](../haiyu-admin-web/package.json)、[版本目录](../haiyu-admin-web/pnpm-workspace.yaml) |
| 微信小程序 | 微信开发者工具、Node 内置测试 | 原生 JS、WXML、WXSS、微信网络与存储 API | [工程配置](../haiyu-miniprogram/project.config.json)、[测试](../haiyu-miniprogram/tests/) |
| GoView | pnpm 8.15.9、Vite 4 | Vue 3、TypeScript 4.6、Naive UI、Pinia、ECharts | [工程配置](../haiyu-report-goview/package.json)、[锁文件](../haiyu-report-goview/pnpm-lock.yaml) |

## 规范与检查

- Java 按芋道现有包结构、接口和异常风格组织。业务规则见[分层指南](architecture/LAYERS.md)，[Java 规范手册](../阿里巴巴Java开发规范手册.pdf)作为参考。
- 管理端使用 [ESLint](../haiyu-admin-web/eslint.config.mjs)、[Stylelint](../haiyu-admin-web/stylelint.config.js)、[Prettier](../haiyu-admin-web/prettier.config.js)、[EditorConfig](../haiyu-admin-web/.editorconfig) 和 [Commitlint](../haiyu-admin-web/.commitlintrc.json)。JS、TS、Vue 使用 UTF-8、LF 和两空格缩进。
- GoView 有独立的 [ESLint](../haiyu-report-goview/.eslintrc.cjs)、[格式化配置](../haiyu-report-goview/prettier.config.js)和 [Commitlint](../haiyu-report-goview/.commitlintrc.js)。[工程忽略规则](../haiyu-report-goview/.gitignore)排除了本地 `.husky` 目录，提交检查是否生效需核对实际配置。
- 数据库与隔离脚本以 MySQL 8 为主，文件授权回归要求 Redis 7+。RocketMQ、支付等外部能力按目标环境单独验证。

[准备环境](guides/setup.md) · [选择验证范围](guides/testing.md)
