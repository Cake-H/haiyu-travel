package cn.iocoder.yudao.module.haiyu.api.fulfillment;

/** 私有凭证元数据。对象相对路径只在内部处理，不返回客户端。 */
public interface PrivateFileApi {

    /** 原文件字节数取自归档记录，备份时另计本地密文的随机数和认证标签。 */
    record Backup(long id, String objectKey, Long plainBytes) {
    }

    /** 按归属查询待备份的私有凭证。 */
    java.util.List<Backup> pendingBackups(long account);

    /** 按门店任务及员工校验上传权限。 */
    boolean canUpload(long store, long task, long staff);

    /** 在调用方事务登记私有对象、摘要和字节数。 */
    long save(long tenant, String object, String type, byte[] digest, long bytes);

    /** 在当前事务绑定业务对象与凭证位置。 */
    void link(long file, String entity, long target, String purpose, int slot);

    /** 校验上传者后将临时附件转入业务记录。 */
    void attach(long tenant, long member, long file, String entity, long target, String purpose);

    /** 校验租户、文件及类型后返回存储键。 */
    String objectKey(long tenant, long file, String type);

    /** 按订单身份和证据类型定位凭证。 */
    long orderFile(long tenant, long order, long customer, String type, String receipt, int side);

    record PublicMedia(int type, String url, String hotspots) {
    }

    /** 仅返回可公开展示的车型资源。 */
    java.util.List<PublicMedia> publicMedia(long store, long vehicle);

    /** 随交接事务核对每一处照片和摘要并取消临时有效期。 */
    void retainHandover(long task, long staff, java.util.List<Long> files);
}
