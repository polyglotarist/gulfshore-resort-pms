package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.TaskPriority;
import com.gulfshore.pms.enums.TaskStatus;
import com.gulfshore.pms.enums.TaskType;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id,
        Long roomId,
        String roomNumber,
        TaskType type,
        TaskPriority priority,
        TaskStatus status,
        Long assignedToId,
        String assignedToName,
        LocalDate scheduledFor,
        String notes,
        Instant completedAt) {
}
