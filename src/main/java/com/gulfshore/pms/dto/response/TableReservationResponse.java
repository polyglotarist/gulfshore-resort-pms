package com.gulfshore.pms.dto.response;

import java.time.LocalDateTime;

public record TableReservationResponse(Long id, String guestName, Integer partySize,
                                       LocalDateTime reservedAt, String notes) {
}
