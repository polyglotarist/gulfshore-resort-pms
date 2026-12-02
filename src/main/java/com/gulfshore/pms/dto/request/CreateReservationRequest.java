package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.RatePlan;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateReservationRequest(
        @NotNull @Schema(example = "1") Long guestId,
        @NotNull @Schema(example = "1") Long roomTypeId,
        @NotNull @FutureOrPresent @Schema(example = "2026-12-20") LocalDate checkIn,
        @NotNull @Future @Schema(example = "2026-12-23") LocalDate checkOut,
        @NotNull @Min(1) @Schema(example = "2") Integer adults,
        @NotNull @Min(0) @Schema(example = "0") Integer children,
        @NotNull @Schema(example = "BEST_AVAILABLE") RatePlan ratePlan) {
}
