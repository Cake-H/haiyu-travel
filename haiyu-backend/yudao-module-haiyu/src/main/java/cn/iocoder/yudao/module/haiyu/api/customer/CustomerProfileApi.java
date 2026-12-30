package cn.iocoder.yudao.module.haiyu.api.customer;

import java.util.List;

/** 本人可在营业门店开户。代客业务只能使用该店已关联的客户。 */
public interface CustomerProfileApi {

    record Summary(boolean restricted, int violations, int damage, int invoices, int tickets) {
    }

    record Profile(Summary summary, List<String> orders) {
    }

    long resolve(long store, long member);

    Profile lookup(long store, long member);

}
