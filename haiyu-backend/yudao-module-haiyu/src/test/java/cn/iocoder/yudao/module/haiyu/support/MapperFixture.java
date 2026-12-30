package cn.iocoder.yudao.module.haiyu.support;

import cn.iocoder.yudao.framework.datapermission.config.YudaoDataPermissionAutoConfiguration;
import cn.iocoder.yudao.framework.datapermission.core.rule.DataPermissionRule;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.db.TenantDatabaseInterceptor;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.util.List;
import javax.sql.DataSource;

/** 使用实际业务 Mapper XML 和芋道拦截器，测试不另写查询实现。 */
public final class MapperFixture {

    private MapperFixture() {
    }

    public static SqlSessionTemplate session(DataSource db, DataPermissionRule... rules) throws Exception {
        MybatisPlusInterceptor plugins = new MybatisPlusInterceptor();
        plugins.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantDatabaseInterceptor(new TenantProperties())));
        YudaoDataPermissionAutoConfiguration permissions = new YudaoDataPermissionAutoConfiguration();
        permissions.dataPermissionRuleHandler(plugins, permissions.dataPermissionRuleFactory(List.of(rules)));
        plugins.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(db);
        factory.setPlugins(plugins);
        factory.setMapperLocations(new PathMatchingResourcePatternResolver()
                .getResources("classpath*:mapper/{operations,platform,report}/*Mapper.xml"));
        return new SqlSessionTemplate(factory.getObject());
    }
}
