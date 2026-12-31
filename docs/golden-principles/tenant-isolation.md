# 租户与门店数据隔离

功能权限决定能否执行动作，数据权限决定动作能触及哪些记录。门店读写都要满足这两个条件。

## 推荐

先核对登录员工与租户上下文，再向部门权限 API 获取范围。以下片段展示如何区分全部、部分和空授权。

```java
if (permission == null) {
    throw exception(FORBIDDEN);
}
Set<Long> orgIds = permission.getDeptIds() == null ? Set.of() : permission.getDeptIds();
return new StoreScope(tenantId, Boolean.TRUE.equals(permission.getAll()) ? null : orgIds);
```

[StoreServiceImpl](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/service/store/StoreServiceImpl.java) 的 `currentScope` 中，只有明确授予全部部门时才返回空引用。
[StoreMapper](../../haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/dal/mysql/store/StoreMapper.java) 始终限制租户。空集合走无结果条件，有部门时应用集合过滤。

## 避免

```java
// 反例，空授权时省略了部门条件
if (orgIds != null && !orgIds.isEmpty()) {
    query.in(StoreDO::getOrgId, orgIds);
}
```

也不要把客户端提交的租户或门店 ID 直接当作授权结果。

## 回归场景

- 全部门、部分部门、空集、权限响应缺失和跨租户访问分别验证。
- 门店换部门时，同时检查原记录可见性和新部门授权。
- 平台代访使用独立授权路径。普通员工门店维护拒绝代访上下文。
- 参照[服务测试](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/service/store/StoreServiceTest.java)和[数据权限测试](../../haiyu-backend/yudao-module-haiyu/src/test/java/cn/iocoder/yudao/module/haiyu/framework/Batch2ArchitectureAndSecurityTest.java)。
