package cn.iocoder.yudao.module.haiyu.dal.mysql.platform;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 只读取全局菜单的能力标识。重名或缺失时由调用方拒绝授权。 */
@Mapper
public interface TenantCapabilityMapper {

    @Select("""
            SELECT m.id
            FROM system_menu m
            WHERE m.deleted = 0 AND m.status = 0 AND m.path = #{path}
              AND ((m.parent_id = 0 AND m.path IN ('/member', '/bpm'))
                OR EXISTS (SELECT 1 FROM system_menu root WHERE root.id = m.parent_id
                           AND root.parent_id = 0 AND root.path = '/mall'
                           AND root.deleted = 0 AND root.status = 0))
            """)
    List<Long> selectMenuIds(@Param("path") String path);
}
