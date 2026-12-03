package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ChangeRoomRequest(@NotNull @Schema(example = "13") Long roomId) {
}
