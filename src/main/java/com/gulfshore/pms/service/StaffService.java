package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.EmployeeRequest;
import com.gulfshore.pms.dto.request.ShiftRequest;
import com.gulfshore.pms.dto.response.EmployeeResponse;
import com.gulfshore.pms.dto.response.ShiftResponse;
import com.gulfshore.pms.enums.Department;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface StaffService {
    EmployeeResponse create(EmployeeRequest request);
    EmployeeResponse update(Long id, EmployeeRequest request);
    EmployeeResponse deactivate(Long id);
    Page<EmployeeResponse> getAll(Department department, Pageable pageable);
    ShiftResponse addShift(ShiftRequest request);
    List<ShiftResponse> getRoster(LocalDate from, LocalDate to);
    List<ShiftResponse> getMyShifts(String email, LocalDate from, LocalDate to);
}
