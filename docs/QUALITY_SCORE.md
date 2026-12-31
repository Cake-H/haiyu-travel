# 质量证据与验证缺口

**文档初始化基线** · 2026-12-30 · 根仓库基准提交 `a62328d7`。工作区可能继续变化，交付验收时需要用目标版本重新验证。

| 范围 | 证据等级 | 已知证据 | 仍需验证 |
| --- | --- | --- | --- |
| 核心与 Mini 架构 | 已核查源码 | [架构检查](../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/ArchitectureTest.java)、[权限测试](../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/Batch2ArchitectureAndSecurityTest.java)和直接持久化预算 | 本轮未运行 Maven。历史报告不能证明现版本通过 |
| 订单与资金 | 有隔离验证入口 | [回归脚本](../haiyu-backend/yudao-module-haiyu/scripts/test_refactor.py)检查本轮报告时间与结果 | 目标环境的联网渠道、重复回执、升级与恢复 |
| 管理后台 | 局部历史检查 | Phase 0 的海域页面与 API 目录 ESLint 抽查通过 | 本轮未重跑全量类型检查、Lint、构建或浏览器联调 |
| 微信小程序 | 本轮执行 | `node --test haiyu-miniprogram/tests/*.test.js` 通过 18 项，失败及跳过均为 0 | 微信编译、真机、支付与上传联调 |
| GoView | 初查发现问题 | Phase 0 抽查中 [axios.ts](../haiyu-report-goview/src/api/axios.ts) 的 `Recordable` 有 3 处 `no-undef`，工程已有[全局声明](../haiyu-report-goview/types/global.d.ts) | 复核 ESLint 配置、类型检查和项目全量构建 |
| CI 与部署 | 仅配置核对 | [流水线说明](guides/deployment.md) | 未读取远端运行状态，未做实际发布 |

等级按可用证据描述，未将源码检查折算为测试通过率。继续改动时从[验证矩阵](guides/testing.md)选择最小相关集合，记录命令、范围、执行时间和跳过原因。问题追踪见[技术债](exec-plans/tech-debt-tracker.md)。
