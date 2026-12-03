package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MaintenanceRequest(
        @NotNull @Schema(example = "1") Long roomId,
        @NotBlank @Size(max = 500) @Schema(example = "Balcony slider stuck, sand in the track") String notes) {
}
