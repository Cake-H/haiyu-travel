package cn.iocoder.yudao.module.haiyu.service.operations;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.REPORT_CURRENCY_INVALID;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreOrderRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreStockRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreVehicleRespVO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.StoreOrderMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.StoreStockMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.StoreVehicleMapper;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 门店车辆、库存和订单台账，共用门店访问校验。 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StoreOperationsServiceImpl implements StoreOperationsService {

    private final StoreService stores;
    private final StoreVehicleMapper vehicles;
    private final StoreStockMapper stock;
    private final StoreOrderMapper orders;
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 核对门店可见性后分页查询车辆。 */
    @Override
    public PageResult<StoreVehicleRespVO> vehicles(long storeId, int pageNo, int pageSize, Integer status) {
        Long tenantId = stores.getStore(storeId).getTenantId();
        var page = vehicles.selectStorePage(tenantId, storeId, page(pageNo, pageSize), status);
        return BeanUtils.toBean(page, StoreVehicleRespVO.class);
    }

    /** 按门店和库存日期读取车辆占用情况。 */
    @Override
    public PageResult<StoreStockRespVO> stock(long storeId, int pageNo, int pageSize, Integer status,
                                               LocalDate stockDate) {
        Long tenantId = stores.getStore(storeId).getTenantId();
        var page = stock.selectStorePage(tenantId, storeId, page(pageNo, pageSize), status, stockDate);
        return new PageResult<>(page.getList().stream().map(row -> {
            StoreStockRespVO result = BeanUtils.toBean(row, StoreStockRespVO.class);
            result.setStatus(row.getStockStatus());
            return result;
        }).toList(), page.getTotal());
    }

    /** 金额在展示层换算为元，时间按门店本地时区展示，持久化金额与时间仍以分和 UTC 计。 */
    @Override
    public PageResult<StoreOrderRespVO> orders(long storeId, int pageNo, int pageSize, Integer status) {
        var store = stores.getStore(storeId);
        Long tenantId = store.getTenantId();
        String zone = store.getTimeZone();
        var page = orders.selectStorePage(tenantId, storeId, page(pageNo, pageSize), status);
        return new PageResult<>(page.getList().stream().map(row -> {
            if (!"CNY".equals(row.getCurrencyCode())) {
                throw exception(REPORT_CURRENCY_INVALID);
            }
            StoreOrderRespVO result = BeanUtils.toBean(row, StoreOrderRespVO.class);
            result.setPayableYuan(yuan(row.getPayableCent()));
            result.setDepositYuan(yuan(row.getDepositCent()));
            result.setRentStart(display(row.getRentStartAt(), zone));
            result.setRentEnd(display(row.getRentEndAt(), zone));
            return result;
        }).toList(), page.getTotal());
    }

    /** 将页码与每页数量转换成芋道分页参数。 */
    private PageParam page(int pageNo, int pageSize) {
        PageParam page = new PageParam();
        page.setPageNo(pageNo);
        page.setPageSize(pageSize);
        return page;
    }

    /** 将分转换成元，仅用于台账展示。 */
    private BigDecimal yuan(Long cents) {
        return cents == null ? null : BigDecimal.valueOf(cents, 2);
    }

    /** 将 UTC 时间按门店时区格式化展示，兼容缺少时间或未配置时区的记录。 */
    private String display(LocalDateTime time, String zone) {
        if (time == null) {
            return null;
        }
        return zone == null || zone.isBlank() ? DISPLAY_TIME.format(time) : RentalOrderQueryApi.local(time, zone);
    }
}
