package com.gulfshore.pms.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record ShiftRequest(
        @NotNull @Schema(example = "1") Long employeeId,
        @NotNull @FutureOrPresent @Schema(example = "2026-12-20") LocalDate date,
        @NotNull @Schema(example = "07:00") LocalTime startTime,
        @NotNull @Schema(example = "15:00") LocalTime endTime,
        @Size(max = 255) String notes) {
}
