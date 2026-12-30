package cn.iocoder.yudao.module.report.api.ajreport;

import cn.iocoder.yudao.module.report.api.ajreport.dto.AjBusinessDataSetRespDTO;
import com.alibaba.fastjson2.JSONObject;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** 业务模块发布的只读数据集，由原生 AJ 设计器按当前登录身份取数。 */
public interface AjBusinessDataSet {

    /** 注册的只读编码，不允许与设计器自建编码重复。 */
    Set<String> codes();

    /** 判断当前身份是否有权看到数据集。 */
    boolean canRead(String code);

    /** 只返回公开字段和参数说明。 */
    AjBusinessDataSetRespDTO describe(String code);

    /** 按当前用户重新校验数据范围，不使用共享缓存。 */
    List<JSONObject> query(String code, Map<String, Object> params);
}
