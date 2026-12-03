package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(Long id, PaymentMethod method, BigDecimal amount,
                              String transactionRef, Instant paidAt) {
}
