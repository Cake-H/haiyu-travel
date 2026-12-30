package cn.iocoder.yudao.module.pay.api.order;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.pay.framework.pay.config.PayProperties;
import cn.iocoder.yudao.module.pay.service.app.PayAppService;
import cn.iocoder.yudao.module.pay.service.channel.PayChannelService;
import cn.iocoder.yudao.module.pay.api.order.dto.PayOrderCreateReqDTO;
import cn.iocoder.yudao.module.pay.api.order.dto.PayOrderRespDTO;
import cn.iocoder.yudao.module.pay.controller.admin.order.vo.PayOrderSubmitReqVO;
import cn.iocoder.yudao.module.pay.enums.PayChannelEnum;
import cn.iocoder.yudao.module.pay.convert.order.PayOrderConvert;
import cn.iocoder.yudao.module.pay.dal.dataobject.order.PayOrderDO;
import cn.iocoder.yudao.module.pay.service.order.PayOrderService;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/**
 * 支付单 API 实现类
 *
 * @author 芋道源码
 */
@Service
public class PayOrderApiImpl implements PayOrderApi {

    @Resource
    private PayOrderService payOrderService;
    @Resource
    private PayAppService payAppService;
    @Resource
    private PayChannelService payChannelService;
    @Resource
    private PayProperties payProperties;

    @Override
    public void validateMiniChannel(String appKey) {
        Long tenant = TenantContextHolder.getTenantId();
        if (!payProperties.isTransactionsEnabled() || tenant == null || TenantContextHolder.isIgnore()) {
            throw invalidParamException("新支付已停用或租户无效");
        }
        var app = payAppService.validatePayApp(appKey);
        var route = payChannelService.validatePayChannel(app.getId(), PayChannelEnum.WX_LITE.getCode());
        if (!tenant.equals(route.getTenantId())
                || !app.getId().equals(route.getAppId())) {
            throw invalidParamException("请核对微信支付应用及渠道");
        }
    }

    @Override
    public Long createOrder(PayOrderCreateReqDTO reqDTO) {
        return payOrderService.createOrder(reqDTO);
    }

    @Override
    public PayOrderRespDTO getOrder(Long id) {
        PayOrderDO order = payOrderService.getOrder(id);
        return PayOrderConvert.INSTANCE.convert2(order);
    }

    @Override
    public void closeOrder(Long id) {
        payOrderService.closeOrder(id);
    }

    @Override
    public void updatePayOrderPrice(Long id, Integer payPrice) {
        payOrderService.updatePayOrderPrice(id, payPrice);
    }

    @Override
    public String submitMiniOrder(Long id, String openId, String userIp) {
        PayOrderSubmitReqVO request = new PayOrderSubmitReqVO();
        request.setId(id);
        request.setChannelCode(PayChannelEnum.WX_LITE.getCode());
        request.setChannelExtras(Map.of("openid", openId));
        return payOrderService.submitOrder(request, userIp).getDisplayContent();
    }

}
