# 持久化与 SQL

海域业务数据访问集中在 Mapper。简单查询沿用 MyBatis-Plus，复杂锁定和批量操作沿用参数化 Mapper XML。

## 推荐

```java
// Service 先计算本次操作的访问范围，再交给 Mapper
StoreDO store = storeMapper.selectStore(scope.tenantId(), scope.orgIds(), id);
if (store == null) {
    throw exception(STORE_NOT_FOUND);
}
```

复杂查询同时核对接口参数名、XML 的 namespace、语句 id 和返回投影。
例如 [RentalPaymentMapper](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/dal/mysql/finance/RentalPaymentMapper.java) 对应[同名 XML](../../haiyu-backend/yudao-module-haiyu/src/main/resources/mapper/finance/RentalPaymentMapper.xml)。
其中 `lockRent` 将订单与客户按租户和客户 ID 关联，同时限制会员及订单状态。

## 避免

```java
// 反例，在 Controller 或 Service 内维护另一条 SQL 路径
jdbc.queryForObject("SELECT status FROM org_store WHERE id = ?", Integer.class, id);
```

参数绑定只处理值的传递。这个反例还缺少访问范围和删除状态过滤，且绕过了项目的持久化约束。

## 边界与验证

- Mapper 返回数据或影响行数。Service 负责权限、业务失败语义和事务。
- 本模块已有 Mapper 接收查询 VO 的约定。跨模块应通过 API 和 DTO 传递必要字段。
- 编号迁移、初始化 SQL 与隔离测试数据各有用途，见[数据库指南](../guides/database-migrations.md)。
- 不增加 JDBC 预算。改动后运行[架构检查及相关集成测试](../guides/testing.md)。
