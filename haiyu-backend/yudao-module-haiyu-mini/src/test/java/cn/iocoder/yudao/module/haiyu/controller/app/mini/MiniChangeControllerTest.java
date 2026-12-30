package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.module.haiyu.api.rental.RentalChangeApi;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.MiniChangeReqVO;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.MiniChangeWithdrawReqVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MiniChangeControllerTest {

    private final RentalChangeApi changes = mock(RentalChangeApi.class);
    private final MiniChangeController controller = new MiniChangeController(changes);
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void preserveLegacyPayloadAndNegativeDifference() throws Exception {
        String json = """
                {"number":"R1","action":"EARLY","end":"2027-01-02T10:00:00","revision":2,
                 "difference":-101,"reason":"提前还车"}
                """;
        var proposal = mapper.readValue(json, RentalChangeApi.Proposal.class);
        var result = new RentalChangeApi.Result(2, 500, -101, 0, 1, "EARLY");
        when(changes.submit(proposal)).thenReturn(result);
        var response = controller.submit(mapper.readValue(json, MiniChangeReqVO.class)).getData();
        assertEquals(mapper.<JsonNode>valueToTree(result), mapper.<JsonNode>valueToTree(response));
        when(changes.history("R1", null)).thenReturn(List.of(result));
        assertEquals(List.of(response), controller.history("R1", null).getData());
    }

    @Test
    void validateDestinationAndWithdrawWithoutStore() throws Exception {
        var invalid = mapper.readValue("""
                {"number":"R1","action":"ADDRESS","destination":{"address":"门店","latitude":91,"longitude":100}}
                """, MiniChangeReqVO.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertFalse(factory.getValidator().validate(invalid).isEmpty());
        }
        controller.withdraw(new MiniChangeWithdrawReqVO("R1", null, "C1"));
        verify(changes).withdraw(new RentalChangeApi.Withdrawal("R1", null, "C1"));
    }

    @Test
    void passTargetVehicleAndDispatcherStoreToPreview() {
        var proposal = new RentalChangeApi.Proposal("R1", 5L, "SWAP", null, null, null, null, null, null, 8L);
        when(changes.preview(proposal)).thenReturn(new RentalChangeApi.Result(1, 100, 0, 0, 1, "SWAP"));
        assertEquals(100, controller.preview(mapper.convertValue(proposal, MiniChangeReqVO.class)).getData().total());
        verify(changes).preview(proposal);
    }
}
