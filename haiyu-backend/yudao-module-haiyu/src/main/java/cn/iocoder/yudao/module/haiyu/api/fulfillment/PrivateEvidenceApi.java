package cn.iocoder.yudao.module.haiyu.api.fulfillment;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/** 单机联调私有证据存储。目录必须位于静态服务之外，仅保存密文。 */
public interface PrivateEvidenceApi {

    long upload(long store, long task, int slot, MultipartFile image) throws IOException;

    long stage(MultipartFile image) throws IOException;

    void attach(long tenant, long member, long file, String entity, long target, String purpose);

    long archive(long tenant, String request, long customer, byte[] pdf) throws IOException;

    /** 在财务导入事务内归档原始账单。 */
    long archiveStatement(long tenant, long operator, byte[] content) throws IOException;

    byte[] read(long tenant, long file, String type) throws IOException;
}
