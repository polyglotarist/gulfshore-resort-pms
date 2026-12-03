package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.ChargeOutlet;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PostChargeRequest(
        @NotNull @Schema(example = "MINIBAR") ChargeOutlet outlet,
        @NotBlank @Size(max = 255) @Schema(example = "Key lime pie and two mojitos") String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) @Schema(example = "48.00") BigDecimal amount) {
}
