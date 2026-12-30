package cn.iocoder.yudao.module.haiyu.support;

import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.db.TenantDatabaseInterceptor;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import javax.sql.DataSource;

public final class MiniMapperFixture {

    private MiniMapperFixture() {
    }

    public static <T> T transactional(T target, Class<T> type, PlatformTransactionManager manager) {
        var interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(manager);
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        interceptor.afterPropertiesSet();
        var factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAdvice(interceptor);
        return type.cast(factory.getProxy());
    }

    public static SqlSessionTemplate session(DataSource db) throws Exception {
        MybatisPlusInterceptor plugins = new MybatisPlusInterceptor();
        plugins.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantDatabaseInterceptor(new TenantProperties())));
        plugins.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(db);
        factory.setPlugins(plugins);
        factory.setMapperLocations(
                new ClassPathResource("mapper/rental/RentalStockMapper.xml"),
                new ClassPathResource("mapper/rental/RentalOrderStateMapper.xml"),
                new ClassPathResource("mapper/rental/RentalReviewMapper.xml"),
                new ClassPathResource("mapper/customer/CustomerCareMapper.xml"),
                new ClassPathResource("mapper/fulfillment/RentalHandoverMapper.xml"),
                new ClassPathResource("mapper/fulfillment/FulfillmentTaskMapper.xml"),
                new ClassPathResource("mapper/rental/RentalChangeMapper.xml"),
                new ClassPathResource("mapper/rental/RentalOrderQueryMapper.xml"),
                new ClassPathResource("mapper/rental/FleetOperationMapper.xml"),
                new ClassPathResource("mapper/rental/RentalReservationMapper.xml"),
                new ClassPathResource("mapper/fulfillment/DeliveryFeeMapper.xml"),
                new ClassPathResource("mapper/rental/RentalOfferMapper.xml"),
                new ClassPathResource("mapper/rental/RentalExpiryMapper.xml"),
                new ClassPathResource("mapper/rental/RentalBookingMapper.xml"),
                new ClassPathResource("mapper/rental/RentalPriceMapper.xml"),
                new ClassPathResource("mapper/rental/RentalCatalogMapper.xml"),
                new ClassPathResource("mapper/fulfillment/ContractDispatchMapper.xml"),
                new ClassPathResource("mapper/finance/RefundAllocationMapper.xml"),
                new ClassPathResource("mapper/finance/RentalPaymentMapper.xml"),
                new ClassPathResource("mapper/finance/RentalSettlementMapper.xml"),
                new ClassPathResource("mapper/finance/ReconciliationMapper.xml"),
                new ClassPathResource("mapper/finance/DepositChargeMapper.xml"),
                new ClassPathResource("mapper/finance/SettlementPostingMapper.xml"),
                new ClassPathResource("mapper/rental/OrderAccessMapper.xml"),
                new ClassPathResource("mapper/integration/ChannelTaskMapper.xml"),
                new ClassPathResource("mapper/customer/CustomerProfileMapper.xml"),
                new ClassPathResource("mapper/customer/CustomerRequestMapper.xml"),
                new ClassPathResource("mapper/finance/RentalInvoiceMapper.xml"),
                new ClassPathResource("mapper/fulfillment/ContractSigningMapper.xml"),
                new ClassPathResource("mapper/finance/CreditDepositMapper.xml"),
                new ClassPathResource("mapper/customer/CustomerIdentityMapper.xml"),
                new ClassPathResource("mapper/integration/EventOutboxMapper.xml"),
                new ClassPathResource("mapper/customer/CustomerCenterMapper.xml"),
                new ClassPathResource("mapper/integration/MiniRequestMapper.xml"),
                new ClassPathResource("mapper/integration/ChannelResourceMapper.xml"),
                new ClassPathResource("mapper/integration/ProviderQueueMapper.xml"),
                new ClassPathResource("mapper/finance/CreditCallbackMapper.xml"),
                new ClassPathResource("mapper/fulfillment/AgreementCallbackMapper.xml"),
                new ClassPathResource("mapper/integration/ProviderDispatchMapper.xml"),
                new ClassPathResource("mapper/integration/ProviderAccountMapper.xml"),
                new ClassPathResource("mapper/integration/MiniWechatBindingMapper.xml"),
                new ClassPathResource("mapper/integration/ProviderCredentialMapper.xml"),
                new ClassPathResource("mapper/channel/TenantChannelProvisionMapper.xml"),
                new ClassPathResource("mapper/customer/MiniStaffMapper.xml"),
                new ClassPathResource("mapper/fulfillment/PrivateFileLinkMapper.xml"),
                new ClassPathResource("mapper/fulfillment/PrivateFileMapper.xml"),
                new ClassPathResource("mapper/finance/RentalRefundMapper.xml"),
                new ClassPathResource("mapper/finance/PaymentRecoveryMapper.xml"),
                new ClassPathResource("mapper/integration/ChannelReceiptMapper.xml"));
        var session = new SqlSessionTemplate(factory.getObject());
        return session;
    }

}
