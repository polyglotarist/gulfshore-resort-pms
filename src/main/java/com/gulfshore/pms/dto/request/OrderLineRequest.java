package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OrderLineRequest(
        @NotNull @Schema(example = "5") Long menuItemId,
        @Min(1) @Max(20) @Schema(example = "1") int quantity) {
}
