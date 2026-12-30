package cn.iocoder.yudao.module.haiyu.api.integration;

/** 仅供受信回执处理器使用。加锁、业务推进和终态写入必须共用同一事务。 */
public interface ChannelCallbackApi {

    record Ticket(String type, long account, String version, String action, String state,
                  long amount, byte[] digest, String serial) {
    }

    String resolveSms(long account, String serial);

    Ticket lock(String key);

    void reserveReversal(String key, Ticket ticket, byte[] cipher);

    void finish(String key, String state, byte[] digest);

}
