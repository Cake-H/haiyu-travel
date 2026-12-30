package cn.iocoder.yudao.module.pay.controller.admin;

import cn.iocoder.yudao.module.pay.controller.admin.demo.PayDemoOrderController;
import cn.iocoder.yudao.module.pay.controller.admin.demo.PayDemoWithdrawController;
import cn.iocoder.yudao.module.pay.controller.admin.transfer.PayTransferController;
import cn.iocoder.yudao.module.pay.controller.admin.wallet.PayWalletController;
import cn.iocoder.yudao.module.pay.controller.admin.wallet.PayWalletRechargeController;
import cn.iocoder.yudao.module.pay.controller.admin.wallet.PayWalletRechargePackageController;
import cn.iocoder.yudao.module.pay.controller.admin.wallet.PayWalletTransactionController;
import cn.iocoder.yudao.module.pay.controller.app.channel.AppPayChannelController;
import cn.iocoder.yudao.module.pay.controller.app.order.AppPayOrderController;
import cn.iocoder.yudao.module.pay.controller.app.transfer.AppPayTransferController;
import cn.iocoder.yudao.module.pay.controller.app.wallet.AppPayWalletController;
import cn.iocoder.yudao.module.pay.controller.app.wallet.AppPayWalletRechargeController;
import cn.iocoder.yudao.module.pay.controller.app.wallet.AppPayWalletRechargePackageController;
import cn.iocoder.yudao.module.pay.controller.app.wallet.AppPayWalletTransactionController;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 仅检查控制器注册条件，禁止创建支付客户端。 */
class PayEndpointConfigurationTest {

    private static final List<Class<?>> OPTIONAL = List.of(
            PayDemoOrderController.class,
            PayDemoWithdrawController.class,
            PayTransferController.class,
            PayWalletController.class,
            PayWalletRechargeController.class,
            PayWalletRechargePackageController.class,
            PayWalletTransactionController.class,
            AppPayTransferController.class,
            AppPayWalletController.class,
            AppPayWalletRechargeController.class,
            AppPayWalletRechargePackageController.class,
            AppPayWalletTransactionController.class);
    private static final List<Class<?>> TRANSACTIONS = List.of(
            AppPayChannelController.class);

    @Test
    void disabledByDefaultAndSwitchesAreIndependent() {
        verifyRegistration(false, false, false);
        verifyRegistration(true, false, false);
        verifyRegistration(false, true, false);
        verifyRegistration(true, true, false);
        verifyRegistration(false, true, true);
    }

    private void verifyRegistration(boolean optional, boolean transactions, boolean genericOrder) {
        try (var context = new AnnotationConfigApplicationContext()) {
            if (optional || transactions || genericOrder) {
                TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                        "yudao.pay.optional-features-enabled=" + optional,
                        "yudao.pay.transactions-enabled=" + transactions,
                        "yudao.pay.app-generic-order-enabled=" + genericOrder);
            }
            context.register(OPTIONAL.toArray(Class<?>[]::new));
            context.register(TRANSACTIONS.toArray(Class<?>[]::new));
            context.register(AppPayOrderController.class);
            OPTIONAL.forEach(type -> assertEquals(optional, registered(context, type), type.getName()));
            TRANSACTIONS.forEach(type -> assertEquals(transactions, registered(context, type), type.getName()));
            assertEquals(transactions && genericOrder, registered(context, AppPayOrderController.class),
                    AppPayOrderController.class.getName());
        }
    }

    private boolean registered(AnnotationConfigApplicationContext context, Class<?> type) {
        return context.getBeanFactory().getBeanNamesForType(type, false, false).length == 1;
    }
}
