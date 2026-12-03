package com.gulfshore.pms.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;

@Getter
@RequiredArgsConstructor
public enum RatePlan {
    BEST_AVAILABLE(new BigDecimal("1.00"), true),
    NON_REFUNDABLE(new BigDecimal("0.90"), false),
    BREAKFAST_INCLUDED(new BigDecimal("1.15"), true);

    private final BigDecimal multiplier;
    private final boolean refundable;
}
