package cn.iocoder.yudao.server.framework;

import cn.iocoder.yudao.framework.security.config.AuthorizeRequestsCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;

@Configuration(proxyBeanMethods = false)
@Profile("haiyu-ops")
public class HaiyuOpsSecurityConfiguration {

    @Bean
    public AuthorizeRequestsCustomizer haiyuManagementAuthorizeRequestsCustomizer(
            @Value("${management.server.port}") int managementPort) {
        return new AuthorizeRequestsCustomizer() {

            @Override
            public void customize(AuthorizeHttpRequestsConfigurer<HttpSecurity>
                                          .AuthorizationManagerRequestMatcherRegistry registry) {
                registry.requestMatchers(EndpointRequest.to("health", "prometheus"))
                        .access((authentication, context) -> new AuthorizationDecision(
                                context.getRequest().getLocalPort() == managementPort
                                        && "127.0.0.1".equals(context.getRequest().getRemoteAddr())));
            }
        };
    }

}
