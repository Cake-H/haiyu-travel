package cn.iocoder.yudao.module.haiyu.dal.mysql.customer;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.api.customer.dto.StaffBranchDTO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.customer.MiniStaffDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Set;

@Mapper
public interface MiniStaffMapper extends BaseMapperX<MiniStaffDO> {

    default MiniStaffDO selectEnabled(Long tenant, Long member) {
        return selectOne(new LambdaQueryWrapperX<MiniStaffDO>()
                .eq(MiniStaffDO::getTenantId, tenant)
                .eq(MiniStaffDO::getMemberUserId, member)
                .eq(MiniStaffDO::getIsEnabled, true));
    }

    List<StaffBranchDTO> selectBranches(@Param("tenant") long tenant, @Param("departments") Set<Long> departments);

    List<Long> selectOnDuty(@Param("tenant") long tenant, @Param("store") long store);

    boolean hasCustomer(@Param("tenant") long tenant, @Param("store") long store, @Param("member") long member);

    boolean isQualified(@Param("tenant") long tenant, @Param("member") long member);

}
