package cn.iocoder.yudao.module.haiyu.service.mini.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 单次授权。缓存仅保存订单定位信息，始终通过原有下载流程检查门店、分派和会员身份。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class MiniFileGrantService {

    static final Duration TTL = Duration.ofMinutes(2);
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final CustomerAccessApi access;
    private final MiniFileService files;

    public record Grant(String path, long expiresInSeconds) {

        /** 日志中隐藏可兑换的短期文件凭证。 */
        @Override
        public String toString() {
            return "Grant[redacted]";
        }
    }

    public record Download(String type, byte[] content) {
    }

    private record Target(long file, MiniFileService.Selection selection) {
    }

    /** 先检查订单权限，再按租户和会员写入一次性访问令牌。 */
    public Grant issue(MiniFileService.Selection selection) throws JsonProcessingException {
        var member = access.account();
        long file = files.resolve(selection);
        String token = UUID.randomUUID().toString().replace("-", "");

        // 缓存只保留定位文件所需的信息，不存放文件内容。
        String value = mapper.writeValueAsString(new Target(file, selection));
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(member, token), value, TTL))) {
            throw invalidParamException("文件授权暂不可用");
        }
        log.info("租户 {} 会员 {} 申请私有凭证 {}", member.tenant(), member.member(), file);
        return new Grant("/haiyu/mini/file/redeem?token=" + token, TTL.toSeconds());
    }

    /** 按租户和会员原子取出并删除令牌，即使后续权限复查失败也不能再次兑换。 */
    public Download redeem(String token) throws IOException {
        var member = access.account();

        // 先消费再读取文件，避免两个并发下载同时使用同一令牌。
        String value = redis.opsForValue().getAndDelete(key(member, token));
        if (value == null) {
            throw invalidParamException("文件授权已失效，请重新申请");
        }
        Target target = mapper.readValue(value, Target.class);
        return new Download(target.selection().type(), files.download(target.selection(), target.file()));
    }

    /** 将租户、会员和随机值共同作为缓存键。 */
    private String key(CustomerAccessApi.Account member, String token) {
        return "haiyu:file:grant:" + member.tenant() + ":" + member.member() + ":" + token;
    }

}
