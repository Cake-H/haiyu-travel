package cn.iocoder.yudao.module.haiyu.api.integration;

/** 对外查询只使用本企业、当前门店已绑定的业务标识。 */
public interface ChannelResourceApi {

    String vehicle(long store, long vehicle, long account, boolean gps);

    void heartbeat(long store, long vehicle, long account, String serial, boolean online);

    String product(long store, long item, boolean model);

}
