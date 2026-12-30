package cn.iocoder.yudao.module.report.framework.security.config;

import cn.iocoder.yudao.framework.security.core.LoginUser;

/**
 * 报表模块平台管理员判定 SPI：由宿主应用或业务模块按需注入，彻底解除 yudao-module-report 对具体业务配置键的反向耦合。
 */
public interface ReportPlatformAdminVerifier {

    /**
     * 判断当前登录用户是否为有权管理跨租户报表数据源与数据集的平台管理员。
     *
     * @param user 当前登录用户
     * @return 是否为平台管理员
     */
    boolean isPlatformAdmin(LoginUser user);

}
