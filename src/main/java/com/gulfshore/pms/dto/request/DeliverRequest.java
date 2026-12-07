package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.OrderSettlement;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DeliverRequest(
        @NotNull @Schema(example = "CARD") OrderSettlement settlement,
        @Size(max = 100) @Schema(example = "tok_visa", description = "For CARD: tok_visa approves, tok_decline is declined") String cardToken) {
}
