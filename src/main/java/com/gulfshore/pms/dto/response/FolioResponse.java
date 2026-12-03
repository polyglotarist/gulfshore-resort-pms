package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.FolioStatus;

import java.math.BigDecimal;
import java.util.List;

public record FolioResponse(
        Long id,
        Long reservationId,
        String confirmationCode,
        FolioStatus status,
        String currency,
        List<ChargeResponse> charges,
        List<PaymentResponse> payments,
        BigDecimal totalCharges,
        BigDecimal totalPaid,
        BigDecimal balance) {
}
