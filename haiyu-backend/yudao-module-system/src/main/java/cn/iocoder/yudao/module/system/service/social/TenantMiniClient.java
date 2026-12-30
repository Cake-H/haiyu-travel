package cn.iocoder.yudao.module.system.service.social;

/** 安装企业接入模块后，会员小程序仅使用当前租户启用的配置。 */
public interface TenantMiniClient {
    record Credentials(String appId, String secret, String namespace) {
        @Override
        public String toString() {
            return "TenantMiniClient[redacted]";
        }
    }

    Credentials current();
    boolean enabled();
    Long member(String openId);
    String openId(long member);
    void bind(long member, String openId);
    void unbind(long member, String openId);
}
