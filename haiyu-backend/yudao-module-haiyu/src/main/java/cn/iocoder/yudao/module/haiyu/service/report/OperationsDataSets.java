package cn.iocoder.yudao.module.haiyu.service.report;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.report.api.ajreport.AjBusinessDataSet;
import cn.iocoder.yudao.module.report.api.ajreport.dto.AjBusinessDataSetRespDTO;
import com.alibaba.fastjson2.JSONObject;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.BAD_REQUEST;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 为报表组件提供受权限约束的业务数据集。 */
@Component
@RequiredArgsConstructor
public class OperationsDataSets implements AjBusinessDataSet {

    private static final String ORDERS = "biz_store_orders_daily";
    private static final String PAYMENTS = "biz_payment_daily";
    private final BusinessReportService reports;
    private final SecurityFrameworkService security;

    /** 返回已注册的经营数据集编码。 */
    @Override
    public Set<String> codes() {
        return Set.of(ORDERS, PAYMENTS);
    }

    /** 分别校验订单和资金数据的读取权限，数据集编码本身不代表授权。 */
    @Override
    public boolean canRead(String code) {
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (user == null || user.getId() == null || user.getTenantId() == null || user.getVisitTenantId() != null
                || !UserTypeEnum.ADMIN.getValue().equals(user.getUserType()) || TenantContextHolder.isIgnore()
                || !Objects.equals(user.getTenantId(), TenantContextHolder.getTenantId())) {
            return false;
        }
        if (ORDERS.equals(code)) {
            return reports.canReadOrders() && security.hasPermission("haiyu:report:orders") && security.hasPermission("haiyu:store:query");
        }
        return PAYMENTS.equals(code) && reports.canReadPayments()
                && security.hasPermission("haiyu:report:payment")
                && security.hasPermission("pay:order:query") && security.hasPermission("pay:refund:query");
    }

    /** 描述报表可用字段和查询参数。 */
    @Override
    public AjBusinessDataSetRespDTO describe(String code) {
        if (!codes().contains(code)) {
            throw exception(BAD_REQUEST);
        }
        boolean orders = ORDERS.equals(code);
        List<AjBusinessDataSetRespDTO.Param> params = new ArrayList<>();
        if (orders) {
            params.add(new AjBusinessDataSetRespDTO.Param("storeId", "门店编号"));
        }
        params.add(new AjBusinessDataSetRespDTO.Param("start", "开始日期 YYYY-MM-DD"));
        params.add(new AjBusinessDataSetRespDTO.Param("end", "结束日期 YYYY-MM-DD"));
        return new AjBusinessDataSetRespDTO(code, orders ? "门店订单日报" : "支付收退款日报",
                orders ? Set.of("day", "created", "completed", "cancelled", "due")
                        : Set.of("day", "paidCount", "refundCount", "paid", "refund", "net"), params);
    }

    /** 按权限及筛选条件调用对应业务报表。 */
    @Override
    public List<JSONObject> query(String code, Map<String, Object> params) {
        if (!canRead(code)) {
            throw exception(FORBIDDEN);
        }
        try {
            LocalDate start = LocalDate.parse(String.valueOf(params.get("start")));
            LocalDate end = LocalDate.parse(String.valueOf(params.get("end")));
            List<?> rows = ORDERS.equals(code)
                    ? reports.orders(Long.parseLong(String.valueOf(params.get("storeId"))), start, end)
                    : reports.payments(start, end);
            return rows.stream().map(JSONObject::from).toList();
        } catch (NumberFormatException | DateTimeParseException ex) {
            throw exception(BAD_REQUEST, "请填写有效的日报日期及门店编号");
        }
    }
}
