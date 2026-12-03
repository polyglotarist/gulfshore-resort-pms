package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.RatePlan;
import com.gulfshore.pms.enums.ReservationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReservationResponse(
        Long id,
        String confirmationCode,
        Long guestId,
        String guestName,
        String guestEmail,
        Long roomId,
        String roomNumber,
        String roomTypeCode,
        LocalDate checkIn,
        LocalDate checkOut,
        Integer adults,
        Integer children,
        ReservationStatus status,
        RatePlan ratePlan,
        BigDecimal nightlyRate,
        BigDecimal totalAmount,
        BigDecimal cancellationFee) {
}
