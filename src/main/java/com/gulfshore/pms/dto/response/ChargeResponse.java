package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.ChargeOutlet;

import java.math.BigDecimal;
import java.time.Instant;

public record ChargeResponse(Long id, ChargeOutlet outlet, String description,
                             BigDecimal amount, BigDecimal taxAmount, Instant postedAt) {
}
