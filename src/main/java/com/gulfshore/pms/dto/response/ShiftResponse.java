package com.gulfshore.pms.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;

public record ShiftResponse(Long id, Long employeeId, String employeeName, LocalDate date,
                            LocalTime startTime, LocalTime endTime, boolean endsNextDay, String notes) {
}
