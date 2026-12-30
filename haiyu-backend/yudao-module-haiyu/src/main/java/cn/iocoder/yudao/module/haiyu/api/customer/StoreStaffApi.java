package cn.iocoder.yudao.module.haiyu.api.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.dto.StoreStaffDTO;

import java.util.List;
import java.util.Optional;

public interface StoreStaffApi {

    record Operator(long id, String name) {
    }

    Optional<StoreStaffDTO> current();

    List<Operator> onDuty(long storeId);

    boolean canServe(long storeId, long memberId);

    boolean qualified(long memberId);

}
