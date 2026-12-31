# 客户端请求与业务边界

每个客户端沿用本工程的请求库。管理端新增接口优先封装在对应业务 API 中，页面负责交互和展示。

## 推荐

```ts
// 管理端页面
import * as StoreApi from '@/api/haiyu/store'

const result = await StoreApi.getStorePage({ pageNo: 1, pageSize: 10 })
```

[门店 API](../../haiyu-admin-web/src/api/haiyu/store/index.ts) 统一声明参数与响应类型，[页面](../../haiyu-admin-web/src/views/haiyu/store/index.vue) 调用该接口。
操作按钮保留权限指令，服务端独立校验功能和资源权限。

## 避免

```ts
// 反例，页面自行构造另一套请求客户端和身份逻辑
import axios from 'axios'
await axios.get('/admin-api/haiyu/store/page')
```

[报表页面](../../haiyu-admin-web/src/views/haiyu/report/index.vue) 的查询与导出需要分别验证。
提取业务 API 时保留下载、查询参数和错误处理，优先检查相同接口是否已有封装。

## 其他端的差异

- 微信小程序通过 [lib/api.js](../../haiyu-miniprogram/miniprogram/lib/api.js) 发送请求与上传，日期提示由 [trip.js](../../haiyu-miniprogram/miniprogram/lib/trip.js) 处理。
- 可租性、优惠、押金、结算和订单状态由后端计算。提交动作后重新获取服务端状态。
- GoView 通过[自身请求层](../../haiyu-report-goview/src/api/axios.ts)读取租户和用户状态，不引入管理端源码。
- 按[验证矩阵](../guides/testing.md)核对登录失效、无权限、空结果与重复提交。
