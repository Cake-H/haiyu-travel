package cn.iocoder.yudao.module.haiyu.framework.datapermission;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.datapermission.core.rule.DataPermissionRule;
import cn.iocoder.yudao.framework.datapermission.core.rule.dept.DeptDataPermissionRule;
import cn.iocoder.yudao.framework.mybatis.core.util.MyBatisUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Alias;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * 门店级数据权限规则：基于管理员部门数据权限，通过 org_store.org_id 映射约束含 store_id 的核心业务表。
 * 会员端、定时任务与全量数据权限管理员不受该规则限制；无部门范围时 Fail-Closed 返回空集。
 */
@Slf4j
@RequiredArgsConstructor
public class StoreDataPermissionRule implements DataPermissionRule {

    private static final String CONTEXT_KEY = DeptDataPermissionRule.class.getSimpleName();
    private static final Set<String> STORE_TABLES = Set.of(
            "fleet_vehicle",
            "rent_stock_calendar",
            "rent_rental_order",
            "rent_fulfillment_task",
            "rent_handover",
            "rent_incident",
            "rent_violation",
            "fin_payment",
            "fin_refund",
            "fin_deposit",
            "fin_settlement",
            "fin_invoice",
            "svc_ticket",
            "svc_follow_up",
            "svc_order_review"
    );

    private final PermissionCommonApi permissionApi;

    @Override
    public Set<String> getTableNames() {
        return STORE_TABLES;
    }

    @Override
    public Expression getExpression(String tableName, Alias tableAlias) {
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null || ObjUtil.notEqual(loginUser.getUserType(), UserTypeEnum.ADMIN.getValue())) {
            return null;
        }
        DeptDataPermissionRespDTO deptDataPermission = loginUser.getContext(CONTEXT_KEY, DeptDataPermissionRespDTO.class);
        if (deptDataPermission == null) {
            deptDataPermission = permissionApi.getDeptDataPermission(loginUser.getId());
            if (deptDataPermission == null) {
                log.error("[StoreDataPermissionRule] LoginUser({}) 未返回部门数据权限，按 Fail-Closed 拒绝访问", loginUser.getId());
                return new EqualsTo(null, null);
            }
            loginUser.setContext(CONTEXT_KEY, deptDataPermission);
        }
        if (Boolean.TRUE.equals(deptDataPermission.getAll())) {
            return null;
        }
        if (CollUtil.isEmpty(deptDataPermission.getDeptIds())) {
            return new EqualsTo(null, null);
        }
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null || TenantContextHolder.isIgnore()) {
            return new EqualsTo(null, null);
        }
        String deptIds = deptDataPermission.getDeptIds().stream()
                .filter(id -> id != null && id > 0)
                .map(String::valueOf)
                .collect(Collectors.joining(","));
        if (deptIds.isEmpty()) {
            return new EqualsTo(null, null);
        }
        String qualifiedColumn = MyBatisUtils.buildColumn(tableName, tableAlias, "store_id").getFullyQualifiedName();
        String sql = qualifiedColumn + " IN (SELECT id FROM org_store WHERE tenant_id = " + tenantId
                + " AND org_id IN (" + deptIds + ") AND is_deleted = 0)";
        try {
            return CCJSqlParserUtil.parseCondExpression(sql);
        } catch (Exception ex) {
            log.error("[StoreDataPermissionRule] 构建门店数据权限表达式失败，表 {}", tableName, ex);
            return new EqualsTo(null, null);
        }
    }
}
