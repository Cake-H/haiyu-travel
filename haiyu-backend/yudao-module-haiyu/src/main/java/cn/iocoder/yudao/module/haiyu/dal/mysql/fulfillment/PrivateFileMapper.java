package cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi.PublicMedia;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment.PrivateFileDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PrivateFileMapper extends BaseMapperX<PrivateFileDO> {

    List<PrivateFileDO> selectPendingBackups(@Param("tenant") long tenant, @Param("account") long account);

    boolean hasTask(@Param("tenant") long tenant, @Param("store") long store, @Param("task") long task,
                    @Param("staff") long staff);

    List<Long> selectOrderFiles(@Param("tenant") long tenant, @Param("order") long order,
                                @Param("customer") long customer, @Param("type") String type,
                                @Param("receipt") String receipt, @Param("side") int side);

    /** 按员工、任务和槽位锁定仍在有效期内的交接凭证。 */
    List<String> lockHandoverDigest(
            @Param("tenant") long tenant,
            @Param("file") long file,
            @Param("prefix") String prefix,
            @Param("task") long task,
            @Param("slot") int slot);

    /** 保留刚刚核实的交接附件。 */
    int retainHandover(
            @Param("tenant") long tenant,
            @Param("file") long file);

    /** 查询未过期且安全级别允许公开的车型图片。 */
    List<PublicMedia> selectPublicMedia(
            @Param("tenant") long tenant,
            @Param("store") long store,
            @Param("vehicle") long vehicle);
}
