package cn.iocoder.yudao.module.haiyu.controller.admin.review;

import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi;
import cn.iocoder.yudao.module.haiyu.controller.admin.review.vo.RentalCancellationReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.review.vo.RentalReviewReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.review.vo.RentalTierReqVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RentalReviewControllerTest {

    private final RentalReviewApi reviews = mock(RentalReviewApi.class);
    private final RentalReviewController controller = new RentalReviewController(reviews);

    @Test
    void preserveChargeAndReturnReason() {
        var form = new RentalReviewReqVO(1, 7, "里程照片模糊", 101);
        controller.returnHandover(form);
        verify(reviews).returnHandover(new RentalReviewApi.Review(1, 7, "里程照片模糊", 101));
    }

    @Test
    void validateNestedCancellationRates() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var invalid = new RentalCancellationReqVO(1, List.of(new RentalTierReqVO(0, 10001)));
            assertFalse(validator.validate(invalid).isEmpty());
            var valid = new RentalCancellationReqVO(1, List.of(new RentalTierReqVO(0, 10000)));
            assertTrue(validator.validate(valid).isEmpty());
            controller.cancellation(valid);
            verify(reviews).cancellation(new RentalReviewApi.Cancellation(1, List.of(new RentalReviewApi.Tier(0, 10000))));
        }
    }

    @Test
    void preserveConfigurationAndReviewResponseFields() {
        var mapper = new ObjectMapper();
        var config = new RentalReviewApi.Configuration("{}", List.of(
                new RentalReviewApi.TemplateRow(2L, "车型", null, null)), "[]");
        when(reviews.configuration(1)).thenReturn(config);
        assertEquals(mapper.<JsonNode>valueToTree(config), mapper.<JsonNode>valueToTree(controller.configuration(1).getData()));
        var rows = List.of(new RentalReviewApi.ReviewRow(3L, "A", 1, null));
        when(reviews.list(1, RentalReviewApi.Kind.CHANGE, 0)).thenReturn(rows);
        assertEquals(mapper.<JsonNode>valueToTree(rows),
                mapper.<JsonNode>valueToTree(controller.list(1, RentalReviewApi.Kind.CHANGE, 0).getData()));
    }
}
