package cn.iocoder.yudao.module.haiyu.service.customer;

/** 后台代客业务入口，门店员工端另按员工绑定核验。 */
public interface AssistedCustomerService {

    /** 按已授权门店及手机号查找或创建原生会员。 */
    long getOrCreateMember(long store, String mobile, String ip);

    /** 在开单事务内关联并锁定本租户的有效客户。 */
    long resolve(long store, long member);
}
