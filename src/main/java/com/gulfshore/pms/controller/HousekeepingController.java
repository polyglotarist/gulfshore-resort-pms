package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.request.AssignTaskRequest;
import com.gulfshore.pms.dto.request.MaintenanceRequest;
import com.gulfshore.pms.dto.response.TaskResponse;
import com.gulfshore.pms.enums.TaskStatus;
import com.gulfshore.pms.service.HousekeepingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/housekeeping")
@RequiredArgsConstructor
@Tag(name = "Housekeeping", description = "Cleaning tasks, inspections and maintenance")
public class HousekeepingController {

    private final HousekeepingService housekeepingService;

    @GetMapping("/tasks")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','HOUSEKEEPER')")
    @Operation(summary = "Tasks for a day (default today), optionally by status")
    public Page<TaskResponse> getTasks(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) TaskStatus status,
            @ParameterObject Pageable pageable) {
        return housekeepingService.getTasks(date, status, pageable);
    }

    @GetMapping("/tasks/mine")
    @PreAuthorize("hasRole('HOUSEKEEPER')")
    @Operation(summary = "My open tasks, highest priority first")
    public List<TaskResponse> myTasks(Authentication authentication) {
        return housekeepingService.getMyOpenTasks(authentication.getName());
    }

    @PatchMapping("/tasks/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Assign a task to a housekeeper")
    public TaskResponse assign(@PathVariable Long id, @Valid @RequestBody AssignTaskRequest request) {
        return housekeepingService.assign(id, request.employeeId());
    }

    @PatchMapping("/tasks/{id}/start")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','HOUSEKEEPER')")
    @Operation(summary = "Start a task")
    public TaskResponse start(@PathVariable Long id) {
        return housekeepingService.start(id);
    }

    @PatchMapping("/tasks/{id}/complete")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','HOUSEKEEPER')")
    @Operation(summary = "Mark a task done")
    public TaskResponse complete(@PathVariable Long id) {
        return housekeepingService.complete(id);
    }

    @PatchMapping("/tasks/{id}/inspect")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Inspect a finished task; a departure clean or the last open maintenance task puts the room back on sale")
    public TaskResponse inspect(@PathVariable Long id) {
        return housekeepingService.inspect(id);
    }

    @PostMapping("/maintenance")
    @PreAuthorize("!hasRole('GUEST')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Report a maintenance issue; takes the room out of order")
    public TaskResponse reportMaintenance(@Valid @RequestBody MaintenanceRequest request) {
        return housekeepingService.reportMaintenance(request.roomId(), request.notes());
    }
}
