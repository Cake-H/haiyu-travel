# 接口与身份边界

下表使用后端常用路由前缀。客户端基础地址、反向代理和运行配置可能改变完整 URL。联调时逐段拼接前缀、类映射和方法映射，避免重复添加前缀。

| 调用方 | 接口示例 | 服务端核对 |
| --- | --- | --- |
| 管理后台 | `GET /admin-api/haiyu/store/page` | 员工身份、功能权限、租户和部门范围 |
| 微信会员 | `POST /app-api/haiyu/mini/payment/submit` | 登录会员、微信绑定、商户、订单归属及收款类型 |
| 支付模块通知 | Mini payment 下的 `notify` 和 `refund-notify` | 内部通知来源、商户单号和渠道结果 |
| 海域经营报表 | `/admin-api/haiyu/reports/{类型}` 及 `/export` | 类型、日期、门店范围与查询和导出权限 |
| GoView 项目管理 | `GET /admin-api/report/go-view/project/my-page` | 芋道 Report 模块的项目查询权限和可见性 |

## 门店分页与更新

1. [门店页](../../haiyu-admin-web/src/views/haiyu/store/index.vue) 调用 [StoreApi](../../haiyu-admin-web/src/api/haiyu/store/index.ts)，再由[统一请求封装](../../haiyu-admin-web/src/config/axios/)处理请求。
2. [StoreController](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/controller/admin/store/StoreController.java) 校验 `haiyu:store:query`、`create` 或 `update` 对应的完整权限码。分页返回 `CommonResult<PageResult<StoreRespVO>>`。
3. [服务实现](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/store/StoreServiceImpl.java) 计算员工所属租户及部门范围。[Mapper](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/dal/mysql/store/StoreMapper.java) 将范围用于查询。更换部门要同时验证原记录可见和目标部门可用。
4. 修改字段时对应检查 API 类型、请求和响应 VO、服务映射、SQL 及[权限测试](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/service/store/StoreServiceTest.java)。

## 微信收款与通知

- [小程序请求库](../../haiyu-miniprogram/miniprogram/lib/api.js) 维护会员会话。店铺作业还需验证当前会员绑定、可执行动作和资源归属。
- [MiniPaymentController](../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/controller/app/mini/MiniPaymentController.java) 的提交路径进入 [MiniCheckoutService](../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/service/mini/finance/MiniCheckoutService.java)，区分首款、补款和改期差价。
- [MiniPaymentService](../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/service/mini/finance/MiniPaymentService.java) 复核当前企业及会员，调用 [RentalPaymentApi](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/api/finance/RentalPaymentApi.java)。提交收款与确认到账是两个步骤。
- 支付通知进入 `sync`，退款通知进入 `reconcile`。通知使用独立校验，不能以页面返回值确认到账。见[通知测试](../../haiyu-backend/yudao-module-haiyu-mini/src/test/java/cn/iocoder/yudao/module/haiyu/controller/app/mini/MiniPaymentControllerSecurityTest.java)和[资金核对](../golden-principles/transaction-consistency.md)。

## 报表与大屏

[海域报表页](../../haiyu-admin-web/src/views/haiyu/report/index.vue) 的查询与导出对应海域经营报表入口。GoView 的[项目 API](../../haiyu-report-goview/src/api/path/project.api.ts) 使用[大屏请求封装](../../haiyu-report-goview/src/api/axios.ts)，服务端对应 [GoViewProjectController](../../haiyu-backend/yudao-module-report/src/main/java/cn/iocoder/yudao/module/report/controller/admin/goview/GoViewProjectController.java)。两套权限、字段和分页契约分别验证。

跨端改动至少对照一次成功请求和一次拒绝请求，核对错误码、字段单位、权限和旧客户端行为。产品台账与运行中的路由差异记入[技术债](../exec-plans/tech-debt-tracker.md)。
