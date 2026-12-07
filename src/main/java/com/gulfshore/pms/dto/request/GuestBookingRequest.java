package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.RatePlan;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** A signed-in guest booking for themselves. The card guarantees the stay; it is paid at the resort. */
public record GuestBookingRequest(
        @NotNull @Schema(example = "1") Long roomTypeId,
        @NotNull @Schema(example = "2026-12-20") LocalDate checkIn,
        @NotNull @Schema(example = "2026-12-23") LocalDate checkOut,
        @NotNull @Min(1) @Max(10) @Schema(example = "2") Integer adults,
        @NotNull @Min(0) @Max(10) @Schema(example = "0") Integer children,
        @NotNull @Schema(example = "BEST_AVAILABLE") RatePlan ratePlan,
        @NotBlank @Size(max = 100) @Schema(example = "tok_visa", description = "Test cards: tok_visa approves, tok_decline is declined") String cardToken) {
}
