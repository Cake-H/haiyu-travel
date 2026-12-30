package cn.iocoder.yudao.module.haiyu.service.report;

import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.PaymentDayRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.StoreFundDayRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.StoreOrderDayRespVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.report.BusinessReportMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.report.StoreBusinessDay;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.*;

/** 汇总门店订单和支付数据。 */
@Service
@RequiredArgsConstructor
public class BusinessReportServiceImpl implements BusinessReportService {

    private static final int MAX_REPORT_DAYS = 31;
    private static final String REPORT_MENU = "haiyu:report:query";
    private static final String FUND_QUERY = "haiyu:report:funds";
    private static final String STORE_QUERY = "haiyu:store:query";

    private final StoreService stores;
    private final PermissionApi permissions;
    private final BusinessReportMapper mapper;

    /** 门店营业日按当地时区确定边界，区间首尾避免重复统计。 */
    @Override
    public List<StoreOrderDayRespVO> orders(long storeId, LocalDate start, LocalDate end) {
        StoreDO store = stores.getStore(storeId);
        if (!canReadOrders()) {
            throw exception(FORBIDDEN);
        }
        List<StoreBusinessDay> days = businessDays(store, start, end);
        var rows = mapper.selectOrders(store.getTenantId(), storeId, store.getOrgId(), store.getTimeZone(),
                days.get(0).start(), days.get(days.size() - 1).end(), days);
        if (rows.isEmpty()) {
            verifyEmptyScope(store);
        }
        if (rows.stream().anyMatch(row -> row.invalidCurrency() > 0)) {
            throw exception(REPORT_CURRENCY_INVALID);
        }
        return rows.stream()
                .map(row -> new StoreOrderDayRespVO(row.day(), row.created(), row.completed(), row.cancelled(),
                        row.dueCent().movePointLeft(2)))
                .toList();
    }

    /** 按支付记账日期汇总本企业收支。 */
    @Override
    @Transactional(readOnly = true)
    public List<PaymentDayRespVO> payments(LocalDate start, LocalDate end) {
        if (!canReadPayments()) {
            throw exception(FORBIDDEN);
        }
        Long tenant = TenantContextHolder.getRequiredTenantId();
        validateRange(start, end);
        if (mapper.hasUndatedPayments(tenant)) {
            throw exception(REPORT_PAYMENT_TIME_MISSING);
        }
        return mapper.selectPayments(tenant, start.atStartOfDay(), end.plusDays(1).atStartOfDay())
                .stream().map(this::toPaymentDay).toList();
    }

    /** 将查询日期转换为资金报表日期。 */
    private PaymentDayRespVO toPaymentDay(BusinessReportMapper.PaymentTotals row) {
        BigDecimal paid = row.paidCent().movePointLeft(2);
        BigDecimal refund = row.refundCent().movePointLeft(2);
        return new PaymentDayRespVO(row.day(), row.paidCount(), row.refundCount(), paid, refund, paid.subtract(refund));
    }

    /** 核对财务报表的访问范围。 */
    @Override
    public boolean canReadPayments() {
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        if (user == null || user.getId() == null || tenant == null || TenantContextHolder.isIgnore() || user.getVisitTenantId() != null
                || !tenant.equals(user.getTenantId()) || !UserTypeEnum.ADMIN.getValue().equals(user.getUserType())) {
            return false;
        }
        DeptDataPermissionRespDTO scope = permissions.getDeptDataPermission(user.getId());
        return scope != null && Boolean.TRUE.equals(scope.getAll())
                && permissions.areTenantPermissionsEnabled(Set.of(REPORT_MENU, "haiyu:report:payment",
                        "pay:order:query", "pay:refund:query"));
    }

    /** 核验订单日报是否在当前租户套餐中启用。 */
    @Override
    public boolean canReadOrders() {
        return permissions.areTenantPermissionsEnabled(Set.of(REPORT_MENU, STORE_QUERY, "haiyu:report:orders"));
    }

    /** 限制日期先后次序和单次报表查询跨度。 */
    private void validateRange(LocalDate start, LocalDate end) {
        if (start == null || end == null || end.isBefore(start)
                || ChronoUnit.DAYS.between(start, end) >= MAX_REPORT_DAYS
                || start.getYear() < 1000 || end.getYear() >= 9999) {
            throw exception(REPORT_RANGE_INVALID);
        }
    }

    /** 只读经营账。已入账的扣款与冲正按照各自记账日计入，禁止把押金当作营业收入。 */
    @Override
    public List<StoreFundDayRespVO> funds(long storeId, LocalDate start, LocalDate end) {
        return readFunds(storeId, start, end, Set.of(REPORT_MENU, STORE_QUERY, FUND_QUERY));
    }

    /** 导出动作与查询动作必须同时开通。 */
    @Override
    public List<StoreFundDayRespVO> exportFunds(long storeId, LocalDate start, LocalDate end) {
        return readFunds(storeId, start, end, Set.of(REPORT_MENU, STORE_QUERY, FUND_QUERY, "haiyu:report:funds-export"));
    }

    /** 查询和下载在同一入口检查完整套餐，异常分录使整次请求失败。 */
    private List<StoreFundDayRespVO> readFunds(long storeId, LocalDate start, LocalDate end, Set<String> actions) {
        StoreDO store = stores.getStore(storeId);
        if (!permissions.areTenantPermissionsEnabled(actions)) {
            throw exception(FORBIDDEN);
        }
        List<StoreBusinessDay> days = businessDays(store, start, end);
        var rows = mapper.selectFunds(store.getTenantId(), storeId, store.getOrgId(), store.getTimeZone(),
                days.get(0).start(), days.get(days.size() - 1).end(), days);
        if (rows.isEmpty()) {
            verifyEmptyScope(store);
        }
        if (rows.stream().anyMatch(row -> row.invalidEntries() > 0)) {
            throw exception(REPORT_LEDGER_INVALID);
        }
        return rows.stream()
                .map(row -> new StoreFundDayRespVO(row.day(), row.currency(), row.incomeCent().movePointLeft(2),
                        row.rentalDepositCent().movePointLeft(2), row.violationDepositCent().movePointLeft(2),
                        row.refundCent().movePointLeft(2), row.sharingCent().movePointLeft(2)))
                .toList();
    }

    /** 订单与资金共用同一组左闭右开的门店日界。 */
    private List<StoreBusinessDay> businessDays(StoreDO store, LocalDate start, LocalDate end) {
        validateRange(start, end);
        ZoneId zone = ZoneId.of(store.getTimeZone());
        return start.datesUntil(end.plusDays(1)).map(day -> StoreBusinessDay.of(day, zone)).toList();
    }

    /** 空集可能来自门店改绑或时区变化，拒绝为失效范围生成空白文件。 */
    private void verifyEmptyScope(StoreDO previous) {
        StoreDO current = stores.getStore(previous.getId());
        if (!previous.getOrgId().equals(current.getOrgId()) || !previous.getTimeZone().equals(current.getTimeZone())) {
            throw exception(FORBIDDEN);
        }
    }
}
