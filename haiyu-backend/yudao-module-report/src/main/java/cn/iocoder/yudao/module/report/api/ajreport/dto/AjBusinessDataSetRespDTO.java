package cn.iocoder.yudao.module.report.api.ajreport.dto;

import java.util.List;
import java.util.Set;

/** 业务数据集的公开元数据，不包含脚本、样本数据或数据源配置。 */
public record AjBusinessDataSetRespDTO(String code, String name, Set<String> sampleFields, List<Param> params) {

    /** 业务数据集仅接受必填的字符串参数。 */
    public record Param(String name, String description) {
    }
}
