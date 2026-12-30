package cn.iocoder.yudao.module.haiyu.service.mini.fulfillment;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerAccessServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.redisson.config.Config;
import org.redisson.spring.data.connection.RedissonConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@EnabledIfEnvironmentVariable(named = "HAIYU_FILE_REDIS_PORT", matches = "[0-9]+")
class MiniFileGrantRedisTest {

    private final CustomerAccessApi access = mock(CustomerAccessServiceImpl.class);
    private final MiniFileService files = mock(MiniFileService.class);
    private final MiniFileService.Selection target = new MiniFileService.Selection("order", 2L, "CONTRACT", null, 0);
    private final CustomerAccessApi.Account owner = new CustomerAccessApi.Account(8, 12, "", "");
    private RedissonConnectionFactory factory;
    private StringRedisTemplate redis;
    private MiniFileGrantService grants;

    @BeforeEach
    void setup() throws Exception {
        int port = Integer.parseInt(System.getenv("HAIYU_FILE_REDIS_PORT"));
        assertTrue(port > 1024 && port != 6379);
        var config = new Config();
        config.useSingleServer().setAddress("redis://127.0.0.1:" + port)
                .setConnectionMinimumIdleSize(1).setConnectionPoolSize(4)
                .setPassword(System.getenv("HAIYU_FILE_REDIS_PASSWORD"));
        factory = new RedissonConnectionFactory(config);
        factory.afterPropertiesSet();
        redis = new StringRedisTemplate(factory);
        grants = new MiniFileGrantService(redis, new ObjectMapper(), access, files);
        when(access.account()).thenReturn(owner);
        when(files.resolve(target)).thenReturn(41L);
        when(files.download(target, 41L)).thenReturn(new byte[]{1});
    }

    @AfterEach
    void close() throws Exception {
        if (factory != null) {
            factory.destroy();
        }
    }

    @Test
    void singleUseIsAtomicAndBoundToTenantAndMember() throws Exception {
        String token = issue();
        when(access.account()).thenReturn(new CustomerAccessApi.Account(9, 12, "", ""));
        assertThrows(ServiceException.class, () -> grants.redeem(token));
        when(access.account()).thenReturn(new CustomerAccessApi.Account(8, 13, "", ""));
        assertThrows(ServiceException.class, () -> grants.redeem(token));
        when(access.account()).thenReturn(owner);
        var gate = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var left = pool.submit(() -> redeem(token, gate));
            var right = pool.submit(() -> redeem(token, gate));
            gate.countDown();
            assertEquals(1, left.get(10, TimeUnit.SECONDS) + right.get(10, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
        assertThrows(ServiceException.class, () -> grants.redeem(token));
    }

    @Test
    void expiryAndRevocationAreCheckedBeforeReturningContent() throws Exception {
        String token = issue();
        String key = "haiyu:file:grant:8:12:" + token;
        Long ttl = redis.getExpire(key);
        assertTrue(ttl != null && ttl > 0 && ttl <= 120);
        assertTrue(Boolean.TRUE.equals(redis.expire(key, Duration.ZERO)));
        assertThrows(ServiceException.class, () -> grants.redeem(token));
        String issued = issue();
        when(files.download(target, 41L)).thenThrow(invalidParamException("已撤权"));
        assertThrows(ServiceException.class, () -> grants.redeem(issued));
    }

    private String issue() throws Exception {
        var grant = grants.issue(target);
        assertEquals(120L, grant.expiresInSeconds());
        return grant.path().substring(grant.path().indexOf('=') + 1);
    }

    private int redeem(String token, CountDownLatch gate) throws Exception {
        gate.await();
        try {
            return grants.redeem(token).content().length;
        } catch (ServiceException denied) {
            return 0;
        }
    }

}
