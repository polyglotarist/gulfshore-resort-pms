package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.request.EmployeeRequest;
import com.gulfshore.pms.dto.request.ShiftRequest;
import com.gulfshore.pms.dto.response.EmployeeResponse;
import com.gulfshore.pms.dto.response.ShiftResponse;
import com.gulfshore.pms.entity.Employee;
import com.gulfshore.pms.entity.Shift;
import com.gulfshore.pms.enums.Department;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.mapper.StaffMapper;
import com.gulfshore.pms.repository.AppUserRepository;
import com.gulfshore.pms.repository.EmployeeRepository;
import com.gulfshore.pms.repository.ShiftRepository;
import com.gulfshore.pms.service.StaffService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffServiceImpl implements StaffService {

    static final Duration MAX_SHIFT = Duration.ofHours(16);

    private final EmployeeRepository employeeRepository;
    private final ShiftRepository shiftRepository;
    private final AppUserRepository userRepository;
    private final StaffMapper staffMapper;

    @Override
    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        Employee employee = new Employee();
        apply(employee, request);
        Employee saved = employeeRepository.save(employee);
        log.info("Employee {} created in {}", saved.getId(), saved.getDepartment());
        return staffMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public EmployeeResponse update(Long id, EmployeeRequest request) {
        Employee employee = findEmployee(id);
        apply(employee, request);
        return staffMapper.toResponse(employee);
    }

    @Override
    @Transactional
    public EmployeeResponse deactivate(Long id) {
        Employee employee = findEmployee(id);
        employee.setActive(false);
        log.info("Employee {} deactivated", id);
        return staffMapper.toResponse(employee);
    }

    @Override
    public Page<EmployeeResponse> getAll(Department department, Pageable pageable) {
        Page<Employee> page = department == null
                ? employeeRepository.findAll(pageable)
                : employeeRepository.findByDepartment(department, pageable);
        return page.map(staffMapper::toResponse);
    }

    @Override
    @Transactional
    public ShiftResponse addShift(ShiftRequest request) {
        Shift shift = new Shift();
        shift.setShiftDate(request.date());
        shift.setStartTime(request.startTime());
        shift.setEndTime(request.endTime());
        shift.setNotes(request.notes());
        if (request.endTime().equals(request.startTime())) {
            throw new BusinessRuleException("A shift must end at a different time than it starts");
        }
        if (Duration.between(shift.startsAt(), shift.endsAt()).compareTo(MAX_SHIFT) > 0) {
            throw new BusinessRuleException("A shift can't be longer than " + MAX_SHIFT.toHours() + " hours");
        }
        Employee employee = findEmployee(request.employeeId());
        if (!employee.isActive()) {
            throw new BusinessRuleException("Inactive employees can't be rostered");
        }
        // The day before is included because last night's shift can run into this morning
        boolean overlaps = shiftRepository.findByEmployeeIdAndShiftDateBetweenOrderByShiftDateAscStartTimeAsc(
                        employee.getId(), request.date().minusDays(1), request.date().plusDays(1))
                .stream().anyMatch(shift::overlaps);
        if (overlaps) {
            throw new BusinessRuleException("The employee already has an overlapping shift");
        }
        shift.setEmployee(employee);
        return staffMapper.toResponse(shiftRepository.save(shift));
    }

    @Override
    public List<ShiftResponse> getRoster(LocalDate from, LocalDate to) {
        return shiftRepository.findByShiftDateBetweenOrderByShiftDateAscStartTimeAsc(from, to)
                .stream().map(staffMapper::toResponse).toList();
    }

    @Override
    public List<ShiftResponse> getMyShifts(String email, LocalDate from, LocalDate to) {
        Employee me = employeeRepository.findByAppUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Employee for user", email));
        return shiftRepository.findByEmployeeIdAndShiftDateBetweenOrderByShiftDateAscStartTimeAsc(me.getId(), from, to)
                .stream().map(staffMapper::toResponse).toList();
    }

    private void apply(Employee employee, EmployeeRequest request) {
        employee.setFirstName(request.firstName());
        employee.setLastName(request.lastName());
        employee.setDepartment(request.department());
        employee.setPosition(request.position());
        if (request.appUserId() != null) {
            boolean alreadyMine = employee.getAppUser() != null
                    && request.appUserId().equals(employee.getAppUser().getId());
            if (!alreadyMine && employeeRepository.existsByAppUserId(request.appUserId())) {
                throw new BusinessRuleException("User " + request.appUserId() + " is already linked to another employee");
            }
            employee.setAppUser(userRepository.findById(request.appUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("User", request.appUserId())));
        }
    }

    private Employee findEmployee(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", id));
    }
}
