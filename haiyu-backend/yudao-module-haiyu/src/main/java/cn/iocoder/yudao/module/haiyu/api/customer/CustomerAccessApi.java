package cn.iocoder.yudao.module.haiyu.api.customer;

import java.util.List;

/** 移动作业授权取会员绑定、在职状态、功能权限和门店部门范围的交集。 */
public interface CustomerAccessApi {

    record Account(long tenant, long member, String nickname, String mobile) {
    }

    record Branch(long id, String name, long department) {
    }

    record Operator(long id, String name) {
    }

    record Staff(long id, boolean dispatcher, boolean fleet, List<Branch> branches) {
    }

    record Profile(
            String nickname,
            String phone,
            boolean qualified,
            List<Branch> branches,
            boolean fleet,
            boolean dispatcher) {
    }

    List<Operator> onDuty(long storeId);

    Account account();

    Profile profile();

    String phone(long memberId);

    void changePhone(String code);

    Account customer(long store, String phone);

    boolean qualified(Account customer);

    Staff requireStaff(long storeId);
}
