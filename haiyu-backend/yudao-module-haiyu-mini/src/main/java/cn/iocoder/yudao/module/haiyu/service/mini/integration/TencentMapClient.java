package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;

import static java.nio.charset.StandardCharsets.UTF_8;

/** 腾讯地图逆地址解析。 */
@Component
@RequiredArgsConstructor
public class TencentMapClient {

    private final MiniVendorTransport transport;
    private final ProviderRuntime runtime;

    /** 将坐标转换为地址描述，配送范围和收费仍由门店规则确定。 */
    public String address(double lat, double lng) {
        var key = runtime.use("MAP").data().apiKey();
        try {
            String url = "https://apis.map.qq.com/ws/geocoder/v1/?location=" + lat + "," + lng
                    + "&key=" + java.net.URLEncoder.encode(key, UTF_8);
            var res = transport.send(HttpRequest.newBuilder(URI.create(url)).GET(), null, null);
            if (res.path("status").asInt(-1) == 0) {
                return res.path("result").path("address").asText();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            return "";
        }
        return "";
    }

}
