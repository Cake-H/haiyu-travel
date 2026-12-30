package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.SettlementCalculationReqVO;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.SettlementConfirmationReqVO;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.SettlementDisputeReqVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MiniSettlementControllerTest {

    private final RentalSettlementApi api = mock(RentalSettlementApi.class);
    private final MiniSettlementController controller = new MiniSettlementController(api);
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void preserveNullAndNestedEvidenceFields() {
        var evidence = new RentalSettlementApi.Evidence("H1", 1, "1.500", 58, "2026-01-02 00:00:00.000", 2);
        var deposit = new RentalSettlementApi.Deposit(1, 20000, 2);
        var action = new RentalSettlementApi.Action(7, 100, 3, "违章", true);
        var result = new RentalSettlementApi.Summary(List.of(evidence), List.of(deposit), List.of(action),
                null, 0, List.of(new RentalSettlementApi.Deposit(0, 50, 1)));
        when(api.summary("R1", null)).thenReturn(result);
        assertEquals(json.valueToTree(result), json.valueToTree(controller.summary("R1", null).getData()));
    }

    @Test
    void preserveSignedDifferenceAndMileage() throws Exception {
        var amount = new RentalSettlementApi.Amount(2, 100, 0, 0, 1, 0, 102, 101, -1, 0, 0, new BigDecimal("0.500"));
        when(api.calculate(new RentalSettlementApi.Calculation("R1", 1))).thenReturn(amount);
        var request = json.readValue("""
                {"number":"R1","storeId":1}
                """, SettlementCalculationReqVO.class);
        assertEquals(json.valueToTree(amount), json.valueToTree(controller.calculate(request).getData()));
    }

    @Test
    void validateRevisionAndDispute() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertFalse(validator.validate(new SettlementConfirmationReqVO("R1", 0)).isEmpty());
            assertFalse(validator.validate(new SettlementDisputeReqVO("R1", 1, " ")).isEmpty());
        }
        controller.confirm(new SettlementConfirmationReqVO("R1", 3));
        controller.dispute(new SettlementDisputeReqVO("R1", 5, "已支付"));
        verify(api).confirm(new RentalSettlementApi.Confirmation("R1", 3));
        verify(api).dispute(new RentalSettlementApi.Dispute("R1", 5, "已支付"));
    }
}
