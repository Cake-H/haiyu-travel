package cn.iocoder.yudao.module.pay.api.order;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.pay.framework.pay.config.PayProperties;
import cn.iocoder.yudao.module.pay.service.app.PayAppService;
import cn.iocoder.yudao.module.pay.service.channel.PayChannelService;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.pay.dal.dataobject.app.PayAppDO;
import cn.iocoder.yudao.module.pay.dal.dataobject.channel.PayChannelDO;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.pay.controller.admin.order.vo.PayOrderSubmitReqVO;
import cn.iocoder.yudao.module.pay.controller.admin.order.vo.PayOrderSubmitRespVO;
import cn.iocoder.yudao.module.pay.enums.PayChannelEnum;
import cn.iocoder.yudao.module.pay.service.order.PayOrderService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class PayOrderApiImplTest extends BaseMockitoUnitTest {

    @InjectMocks
    private PayOrderApiImpl api;
    @Mock
    private PayOrderService orders;
    @Mock
    private PayProperties properties;
    @Mock
    private PayAppService apps;
    @Mock
    private PayChannelService channels;

    @Test
    void disabledOrForeignRouteCannotPreparePayment() {
        TenantContextHolder.setTenantId(8L);
        try {
            assertThrows(ServiceException.class, () -> api.validateMiniChannel("test"));
            verifyNoInteractions(apps, channels);
            when(properties.isTransactionsEnabled()).thenReturn(true);
            var app = new PayAppDO();
            app.setId(1L);
            var route = new PayChannelDO();
            route.setAppId(1L);
            route.setTenantId(9L);
            when(apps.validatePayApp("test")).thenReturn(app);
            when(channels.validatePayChannel(1L, PayChannelEnum.WX_LITE.getCode())).thenReturn(route);
            assertThrows(ServiceException.class, () -> api.validateMiniChannel("test"));
            route.setTenantId(8L);
            api.validateMiniChannel("test");
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void submitMiniOrderUsesNativeWechatChannel() {
        PayOrderSubmitRespVO response = new PayOrderSubmitRespVO();
        response.setDisplayContent("fixture");
        when(orders.submitOrder(any(), eq("127.0.0.1"))).thenReturn(response);
        assertEquals("fixture", api.submitMiniOrder(31L, "test-user", "127.0.0.1"));
        var request = ArgumentCaptor.forClass(PayOrderSubmitReqVO.class);
        verify(orders).submitOrder(request.capture(), eq("127.0.0.1"));
        assertEquals(31L, request.getValue().getId());
        assertEquals(PayChannelEnum.WX_LITE.getCode(), request.getValue().getChannelCode());
        assertEquals(Map.of("openid", "test-user"), request.getValue().getChannelExtras());
    }
}
