package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.MiniWechatBindingDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MiniWechatBindingMapper extends BaseMapperX<MiniWechatBindingDO> {

    Long lockActiveMember(@Param("tenant") long tenant, @Param("member") long member);

    default LambdaQueryWrapperX<MiniWechatBindingDO> scope(long tenant, long account) {
        return new LambdaQueryWrapperX<MiniWechatBindingDO>()
                .eq(MiniWechatBindingDO::getTenantId, tenant).eq(MiniWechatBindingDO::getAccountId, account);
    }

    default Long member(long tenant, long account, String openId) {
        MiniWechatBindingDO row = selectOne(scope(tenant, account).eq(MiniWechatBindingDO::getOpenId, openId));
        return row == null ? null : row.getMemberId();
    }

    default String openId(long tenant, long account, long member) {
        MiniWechatBindingDO row = selectOne(scope(tenant, account).eq(MiniWechatBindingDO::getMemberId, member));
        return row == null ? null : row.getOpenId();
    }

    /** 替换指定租户、应用和会员的微信绑定记录，返回影响行数由服务层校验。 */
    default int replace(long tenant, long account, long member, String openId) {
        delete(scope(tenant, account).eq(MiniWechatBindingDO::getMemberId, member));
        MiniWechatBindingDO row = new MiniWechatBindingDO();
        row.setTenantId(tenant);
        row.setAccountId(account);
        row.setMemberId(member);
        row.setOpenId(openId);
        return insert(row);
    }

    default int unbind(long tenant, long account, long member, String openId) {
        return delete(scope(tenant, account).eq(MiniWechatBindingDO::getMemberId, member)
                .eq(MiniWechatBindingDO::getOpenId, openId));
    }

}
