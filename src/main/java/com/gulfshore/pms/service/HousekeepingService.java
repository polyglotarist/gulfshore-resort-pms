package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.response.TaskResponse;
import com.gulfshore.pms.enums.TaskPriority;
import com.gulfshore.pms.enums.TaskStatus;
import com.gulfshore.pms.enums.TaskType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface HousekeepingService {
    TaskResponse createTask(Long roomId, TaskType type, TaskPriority priority, LocalDate date, String notes);
    Page<TaskResponse> getTasks(LocalDate date, TaskStatus status, Pageable pageable);
    List<TaskResponse> getMyOpenTasks(String email);
    TaskResponse assign(Long taskId, Long employeeId);
    TaskResponse start(Long taskId);
    TaskResponse complete(Long taskId);
    TaskResponse inspect(Long taskId);
    TaskResponse reportMaintenance(Long roomId, String notes);
}
