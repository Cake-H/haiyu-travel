package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelResourceApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 对接消息、车辆及商品查询。 */
@Service
@RequiredArgsConstructor
public class MiniChannelService {

    private final ProviderRuntime runtime;
    private final CustomerAccessApi access;
    private final RentalOfferApi catalog;
    private final MiniVendorHttp http;
    private final MiniMessageService messages;
    private final ChannelResourceApi resources;

    public record Notices(String template, boolean sms) {}
    public record Send(@NotBlank @Size(max = 40) String number, boolean sms, boolean subscribe) {}

    /** 查询当前企业已配置且可用的消息能力。 */
    public Notices notices() {
        access.account();
        String id = "";
        if (runtime.find("NOTICE").isPresent() && runtime.find("MINI").isPresent()) {
            var c = runtime.inspect("NOTICE").data();
            if (c.apiKey().equals(runtime.require("MINI").external())) {
                id = c.templateId();
            }
        }
        return new Notices(id, runtime.find("SMS").isPresent());
    }

    /** 按用户选择的消息渠道提交订单通知。 */
    public boolean send(Send form) {
        return messages.send(form.number(), form.subscribe(), form.sms());
    }

    /** 按订单归属读取通知送达状态。 */
    public Map<String, String> delivery(String number) {
        return messages.delivery(number);
    }

    /** 渠道调用期间车辆归属可能变化，写入或展示结果前需复核资源关联。 */
    public String vehicle(long store, long vehicle, String type) {
        access.account();
        boolean gps = "GPS".equals(type);
        require(gps || "VIOLATION".equals(type), "不支持的车辆服务");
        var route = runtime.require(type);
        String value = resources.vehicle(store, vehicle, route.id(), gps);
        var result = http.bridge(type, route.id(),"QUERY", UUID.randomUUID().toString(),
                Map.of(gps ? "serial" : "plate", value));
        require("SUCCESS".equals(result.path("status").asText()),"暂未取得车辆状态");
        if (gps) {
            require(result.path("online").isBoolean() && value.equals(result.path("serial").asText()),"设备回执不匹配");
            boolean online = result.get("online").booleanValue();
            require(route.equals(runtime.require(type)), "服务账号已变更");
            resources.heartbeat(store, vehicle, route.id(), value, online);
            return online ? "定位设备在线" : "定位设备离线";
        }
        require(value.equals(result.path("plate").asText()) && result.path("count").isIntegralNumber()
                && result.path("count").canConvertToInt()
                && result.path("count").asInt() >= 0,"违章回执不匹配");
        require(route.equals(runtime.require(type))
                && value.equals(resources.vehicle(store, vehicle, route.id(), false)), "车辆或服务账号已变更");
        return "待核实违章 " + result.path("count").asInt() + " 条，请在后台复核";
    }

    /** 按门店与商品编码查询渠道描述，未配置时不发出外呼。 */
    public String description(long store, long item, String type) {
        catalog.active(store);
        access.account();
        if (runtime.find(type).isEmpty()) {
            return "";
        }
        boolean model = "MODEL".equals(type);
        require(model || "EXTRA".equals(type), "不支持的商品服务");
        String code = resources.product(store, item, model);
        var reply = http.bridge(type, runtime.require(type).id(),"QUERY", UUID.randomUUID().toString(),
                Map.of("store", store,"code", code));
        String text = reply.path("description").asText();
        return "SUCCESS".equals(reply.path("status").asText()) && text.length()<=500 ? text : "";
    }
}
