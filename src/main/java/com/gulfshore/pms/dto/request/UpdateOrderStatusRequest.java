package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateOrderStatusRequest(@NotNull @Schema(example = "PREPARING") OrderStatus status) {
}
