package cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi.Signed;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi.Template;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ContractSigningMapper {

    Signed current(@Param("tenant") long tenant, @Param("order") long order, @Param("revision") int revision);

    Template template(@Param("tenant") long tenant, @Param("order") long order);

    List<Long> lockChanges(@Param("tenant") long tenant, @Param("order") long order);

    List<Long> lockContracts(@Param("tenant") long tenant, @Param("order") long order);

    String snapshot(@Param("tenant") long tenant, @Param("order") long order, @Param("revision") int revision);

    int reuse(@Param("tenant") long tenant, @Param("order") long order, @Param("request") String request,
              @Param("form") Template form, @Param("revision") int revision);

    int insertContract(@Param("tenant") long tenant, @Param("order") long order, @Param("request") String request,
                       @Param("form") Template form, @Param("revision") int revision);

    int valid(@Param("tenant") long tenant, @Param("request") String request, @Param("order") long order,
              @Param("customer") long customer, @Param("account") long account);

    int reject(@Param("tenant") long tenant, @Param("request") String request, @Param("order") long order,
               @Param("account") long account);

    int pending(@Param("tenant") long tenant, @Param("request") String request, @Param("order") long order,
                @Param("account") long account);

    int archive(@Param("tenant") long tenant, @Param("reference") String reference, @Param("file") long file,
                @Param("request") String request, @Param("account") long account, @Param("customer") long customer,
                @Param("order") long order);

    List<Long> pendingDispatch(@Param("tenant") long tenant, @Param("cursor") long cursor);

    /** 按当前合同、已签补充协议及实际取车时间核验。 */
    Integer countSignedForPickup(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId);

    /** 核实补充协议的归档文件和访问级别。 */
    Integer countAmendments(
            @Param("tenant") long tenant,
            @Param("changeId") long changeId);

    /** 按原签约账号固定变更或作废请求版本。 */
    int registerChange(
            @Param("tenant") long tenant,
            @Param("changeId") long changeId);

    List<Long> selectVehicles(@Param("tenant") Long tenant, @Param("store") Long store, @Param("model") Long model);

    int disableTemplate(@Param("tenant") Long tenant, @Param("store") Long store, @Param("model") Long model);

    int insertTemplate(@Param("tenant") Long tenant, @Param("store") Long store, @Param("model") Long model,
            @Param("number") String number, @Param("route") Long route, @Param("reference") String reference,
            @Param("text") String text);
}
