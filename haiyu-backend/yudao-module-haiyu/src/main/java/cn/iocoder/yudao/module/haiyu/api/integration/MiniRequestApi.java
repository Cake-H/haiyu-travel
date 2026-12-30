package cn.iocoder.yudao.module.haiyu.api.integration;

/** 申请与渠道凭据在同一事务内固定，调用方只传入已经加密的快照。 */
public interface MiniRequestApi {

    record Work(long tenant, long customer, long entity, String request, String type, int status,
                byte[] payload, byte[] result, Long provider) {
    }

    long create(long customer, String number, String type, long entity, byte[] payload, Long preferred);

    Work lock(String number);

    /** 只读查询当前租户的申请记录，不加行锁，适用于 @Transactional(readOnly = true) 入口。 */
    Work find(String number);

    void authorize(Work request, long account);

    void claim(Work request, long account);

    void saveResult(Work request, int status, byte[] result);

}
