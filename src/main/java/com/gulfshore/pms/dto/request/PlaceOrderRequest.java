package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PlaceOrderRequest(
        @NotNull @Schema(example = "1") Long reservationId,
        @NotEmpty List<@Valid OrderLineRequest> lines,
        @Size(max = 255) @Schema(example = "Extra hot sauce, please") String notes) {
}
