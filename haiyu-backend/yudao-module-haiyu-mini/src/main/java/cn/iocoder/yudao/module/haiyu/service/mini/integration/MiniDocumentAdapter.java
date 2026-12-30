package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.service.mini.customer.MiniIdentityService;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Base64;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 汇总身份证、驾驶证识别结果和身份一致性核验结果。 */
@Component
@RequiredArgsConstructor
public class MiniDocumentAdapter {

    private final MiniProviderService tasks;
    private final MiniIdentityService identities;
    private final TencentDocumentClient http;

    /** 比对证件正反面及不同证件的身份信息，单张识别成功不足以确认身份。 */
    public void process(
            String request,
            long account,
            String version,
            ProviderRuntime.Route identity) throws Exception {
        JsonNode[] faces = new JsonNode[4];
        for (int i = 0; i < faces.length; i++) {
            String image = Base64.getEncoder().encodeToString(identities.document(request, account, i));
            faces[i] = http.tencent(i < 2 ? "IDCardOCR" : "DriverLicenseOCR", account, version,
                    Map.of("ImageBase64", image, "CardSide", i % 2 == 0 ? "FRONT" : "BACK"));
        }
        String name = faces[0].path("Name").asText();
        String number = faces[0].path("IdNum").asText();
        String dates = faces[1].path("ValidDate").asText();
        String driver = faces[2].path("Name").asText();
        String licence = faces[2].path("CardCode").asText();
        String appendix = faces[3].path("CardCode").asText();
        if (name.isBlank() || !number.matches("[0-9]{17}[0-9X]") || !name.equals(driver)
                || !number.equals(licence) || !name.equals(faces[3].path("Name").asText())
                || !matches(number, appendix) || !dates.matches("[0-9]{4}\\.[0-9]{2}\\.[0-9]{2}-(长期|[0-9]{4}\\.[0-9]{2}\\.[0-9]{2})")) {
            tasks.reject(request, account);
            return;
        }
        LocalDate start = LocalDate.parse(faces[2].path("StartDate").asText());
        String end = faces[2].path("EndDate").asText();
        LocalDate until = dates.endsWith("长期") ? null : LocalDate.parse(dates.substring(11).replace('.', '-'));
        var result = http.tencent("IdCardVerification", identity.id(), identity.version(), Map.of("Name", name, "IdCard", number));
        String code = result.path("Result").asText();
        if (!code.matches("0|-[1235]")) {
            throw invalidParamException("实名服务暂不可用");
        }
        identities.verifiedDocuments(request, account, new MiniIdentityService.Documents(name, number, driver, licence,
                faces[2].path("Class").asText(), until, start,
                "长期".equals(end) ? LocalDate.of(9999, 12, 31) : LocalDate.parse(end),
                result.path("RequestId").asText(), "0".equals(code)
                && !LocalDate.parse(dates.substring(0, 10).replace('.', '-')).isAfter(LocalDate.now())));
    }

    /** 兼容完整号码与受支持的掩码格式，拒绝不一致证件。 */
    private boolean matches(String id, String masked) {
        if (id.equals(masked)) {
            return true;
        }
        return masked.matches("[0-9]{5,}\\*+[0-9X]{3,}") && id.startsWith(masked.substring(0, masked.indexOf('*')))
                && id.endsWith(masked.substring(masked.lastIndexOf('*') + 1));
    }
}
