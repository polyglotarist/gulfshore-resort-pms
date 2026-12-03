package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record TableReservationRequest(
        @NotBlank @Size(max = 200) @Schema(example = "Hart, party of 2") String guestName,
        @Min(1) @Max(12) @Schema(example = "2") int partySize,
        @NotNull @Future @Schema(example = "2026-12-20T19:30:00") LocalDateTime reservedAt,
        @Size(max = 255) String notes) {
}
