package com.gulfshore.pms.dto.request;

import com.gulfshore.pms.enums.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PaymentRequest(
        @NotNull @Schema(example = "CARD") PaymentMethod method,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) @Schema(example = "53.52") BigDecimal amount,
        @Schema(example = "tok_visa") String cardToken) {
}
