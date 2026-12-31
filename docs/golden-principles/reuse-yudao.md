# 复用芋道与核心业务 API

先查已有公开契约，再决定是否新增能力。Mini 组合会员、渠道和租赁能力，核心领域服务管理共享业务规则。

## 推荐

在 Mini 端复核会员后调用海域收款 API。以下为省略注入和校验实现的局部示例。

```java
private final RentalPaymentApi payments;

/** 校验当前账号并申请订单首款。 */
public long prepare(CustomerAccessApi.Account member, String number, String merchant, String ip) {
    check(member);
    return payments.prepare(number, merchant, ip);
}
```

[MiniPaymentService](../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/service/mini/finance/MiniPaymentService.java) 保持端侧校验，[核心实现](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/finance/RentalPaymentServiceImpl.java) 处理收款事务。

## 避免

```java
// 反例，Mini 财务编排直接依赖核心持久化和 Pay 内部实现
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalPaymentMapper;
import cn.iocoder.yudao.module.pay.service.order.PayOrderService;
```

需要新查询时，先确认服务提供方的业务口径和身份参数。
如果已有 API 缺字段，评估兼容性后在契约侧补齐，由提供方负责获取数据。

## 允许的差异

- [MiniCheckoutService](../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/service/mini/finance/MiniCheckoutService.java) 组合 Pay 和社交公开 API，这是端侧编排的实际场景。
- 具体禁止项见[架构测试](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/ArchitectureTest.java)。测试夹具可以验证真实 Mapper，生产代码的依赖限制另行检查。
- 修改上游公共能力时，记录影响的原生模块和回归用例。参见[模块地图](../architecture/MODULES.md)。
