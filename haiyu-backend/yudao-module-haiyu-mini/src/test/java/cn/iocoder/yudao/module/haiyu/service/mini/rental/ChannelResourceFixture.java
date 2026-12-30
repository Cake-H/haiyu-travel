package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

interface ChannelResourceFixture {

    @Insert("INSERT INTO fleet_device(tenant_id, provider_account_id, vehicle_id, serial_no) VALUES(8, 7, 1, 'GPS-1')")
    int bind();

    @Update("UPDATE fleet_vehicle SET store_id = 2 WHERE tenant_id = 8 AND id = 1 AND store_id = 1")
    int transfer();

    @Select("SELECT is_online FROM fleet_device WHERE tenant_id = 8 AND serial_no = 'GPS-1'")
    int online();

}
