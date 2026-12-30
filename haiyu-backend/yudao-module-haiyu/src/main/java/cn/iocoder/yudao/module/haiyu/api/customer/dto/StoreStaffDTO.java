package cn.iocoder.yudao.module.haiyu.api.customer.dto;

import java.util.List;

public record StoreStaffDTO(long id, boolean dispatcher, boolean fleet, List<StaffBranchDTO> branches) {
}
