package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateRoomRequest(
        @NotBlank @Size(max = 10) @Schema(example = "916") String number,
        @NotNull @Min(1) @Schema(example = "9") Integer floor,
        @Size(max = 30) @Schema(example = "GULF") String viewType,
        @NotNull @Schema(example = "1") Long roomTypeId) {
}