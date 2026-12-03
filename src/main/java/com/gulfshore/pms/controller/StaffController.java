package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.request.EmployeeRequest;
import com.gulfshore.pms.dto.request.ShiftRequest;
import com.gulfshore.pms.dto.response.EmployeeResponse;
import com.gulfshore.pms.dto.response.ShiftResponse;
import com.gulfshore.pms.enums.Department;
import com.gulfshore.pms.service.StaffService;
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
@RequestMapping("/api/v1/staff")
@RequiredArgsConstructor
@Tag(name = "Staff", description = "Employees and shift roster")
public class StaffController {

    private final StaffService staffService;

    @PostMapping("/employees")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an employee")
    public EmployeeResponse create(@Valid @RequestBody EmployeeRequest request) {
        return staffService.create(request);
    }

    @PutMapping("/employees/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Update an employee")
    public EmployeeResponse update(@PathVariable Long id, @Valid @RequestBody EmployeeRequest request) {
        return staffService.update(id, request);
    }

    @PatchMapping("/employees/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Deactivate an employee who has left")
    public EmployeeResponse deactivate(@PathVariable Long id) {
        return staffService.deactivate(id);
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "List employees, optionally by department")
    public Page<EmployeeResponse> getAll(@RequestParam(required = false) Department department,
                                         @ParameterObject Pageable pageable) {
        return staffService.getAll(department, pageable);
    }

    @PostMapping("/shifts")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a shift to the roster (an end time before the start time ends the next day, e.g. 23:00-07:00)")
    public ShiftResponse addShift(@Valid @RequestBody ShiftRequest request) {
        return staffService.addShift(request);
    }

    @GetMapping("/shifts")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Roster for a date range")
    public List<ShiftResponse> roster(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return staffService.getRoster(from, to);
    }

    @GetMapping("/me/shifts")
    @PreAuthorize("!hasRole('GUEST')")
    @Operation(summary = "My own shifts")
    public List<ShiftResponse> myShifts(Authentication authentication,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return staffService.getMyShifts(authentication.getName(), from, to);
    }
}
