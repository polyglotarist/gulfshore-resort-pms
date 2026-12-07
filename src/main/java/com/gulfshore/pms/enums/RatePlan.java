package com.gulfshore.pms.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Getter
@RequiredArgsConstructor
public enum RatePlan {
    BEST_AVAILABLE(new BigDecimal("1.00"), true),
    NON_REFUNDABLE(new BigDecimal("0.90"), false),
    BREAKFAST_INCLUDED(new BigDecimal("1.15"), true);

    private final BigDecimal multiplier;
    private final boolean refundable;

    /** The price per night on this plan, rounded half-up to cents. The one place a nightly rate is worked out. */
    public BigDecimal nightlyRate(BigDecimal baseRate) {
        return baseRate.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
    }
}
