package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.EmployeeRequest;
import com.gulfshore.pms.dto.request.ShiftRequest;
import com.gulfshore.pms.dto.response.ShiftResponse;
import com.gulfshore.pms.entity.AppUser;
import com.gulfshore.pms.entity.Employee;
import com.gulfshore.pms.entity.Shift;
import com.gulfshore.pms.enums.Department;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.mapper.StaffMapper;
import com.gulfshore.pms.repository.AppUserRepository;
import com.gulfshore.pms.repository.EmployeeRepository;
import com.gulfshore.pms.repository.ShiftRepository;
import com.gulfshore.pms.service.impl.StaffServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffServiceImplTest {

    @Mock EmployeeRepository employeeRepository;
    @Mock ShiftRepository shiftRepository;
    @Mock AppUserRepository userRepository;
    @Spy StaffMapper staffMapper = Mappers.getMapper(StaffMapper.class);
    @InjectMocks StaffServiceImpl service;

    private Employee marisol() {
        Employee e = new Employee();
        e.setId(1L);
        e.setFirstName("Marisol");
        e.setLastName("Reyes");
        e.setDepartment(Department.HOUSEKEEPING);
        return e;
    }

    private static final LocalDate DAY = LocalDate.now().plusDays(1);

    private ShiftRequest shift(String start, String end) {
        return new ShiftRequest(1L, DAY, LocalTime.parse(start), LocalTime.parse(end), null);
    }

    private Shift existing(LocalDate date, String start, String end) {
        Shift s = new Shift();
        s.setEmployee(marisol());
        s.setShiftDate(date);
        s.setStartTime(LocalTime.parse(start));
        s.setEndTime(LocalTime.parse(end));
        return s;
    }

    private void rostered(Shift... shifts) {
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(marisol()));
        when(shiftRepository.findByEmployeeIdAndShiftDateBetweenOrderByShiftDateAscStartTimeAsc(1L, DAY.minusDays(1), DAY.plusDays(1)))
                .thenReturn(List.of(shifts));
    }

    @Test
    void addShift_valid_saves() {
        rostered();
        when(shiftRepository.save(any(Shift.class))).thenAnswer(inv -> inv.getArgument(0));

        ShiftResponse response = service.addShift(shift("07:00", "15:00"));

        assertThat(response.employeeName()).isEqualTo("Marisol Reyes");
        assertThat(response.startTime()).isEqualTo(LocalTime.of(7, 0));
        assertThat(response.endsNextDay()).isFalse();
    }

    @Test
    void addShift_endingWhenItStarts_throws() {
        assertThatThrownBy(() -> service.addShift(shift("07:00", "07:00")))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void addShift_overnight_endsTheNextDay() {
        rostered();
        when(shiftRepository.save(any(Shift.class))).thenAnswer(inv -> inv.getArgument(0));

        ShiftResponse response = service.addShift(shift("23:00", "07:00"));

        assertThat(response.endsNextDay()).isTrue();
        assertThat(response.date()).isEqualTo(DAY);
    }

    @Test
    void addShift_longerThan16Hours_throws() {
        assertThatThrownBy(() -> service.addShift(shift("07:00", "06:00")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("16 hours");
    }

    @Test
    void addShift_overlappingLastNightsOvernightShift_throws() {
        rostered(existing(DAY.minusDays(1), "23:00", "07:00"));

        assertThatThrownBy(() -> service.addShift(shift("06:00", "10:00")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("overlapping");
    }

    @Test
    void addShift_startingAsLastNightsShiftEnds_isAllowed() {
        rostered(existing(DAY.minusDays(1), "23:00", "07:00"));
        when(shiftRepository.save(any(Shift.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.addShift(shift("07:00", "15:00")).startTime()).isEqualTo(LocalTime.of(7, 0));
    }

    @Test
    void addShift_overnightRunningIntoTomorrowsShift_throws() {
        rostered(existing(DAY.plusDays(1), "06:00", "14:00"));

        assertThatThrownBy(() -> service.addShift(shift("22:00", "07:00")))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void addShift_overlapping_throws() {
        rostered(existing(DAY, "07:00", "15:00"));

        assertThatThrownBy(() -> service.addShift(shift("07:00", "15:00")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("overlapping");
    }

    @Test
    void addShift_forInactiveEmployee_throws() {
        Employee inactive = marisol();
        inactive.setActive(false);
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> service.addShift(shift("07:00", "15:00")))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void deactivate_keepsTheEmployeeButMarksInactive() {
        Employee e = marisol();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));

        assertThat(service.deactivate(1L).active()).isFalse();
    }

    @Test
    void getMyShifts_withoutEmployeeRecord_throwsNotFound() {
        when(employeeRepository.findByAppUserEmail("guest@gulfshore.test")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMyShifts("guest@gulfshore.test", LocalDate.now(), LocalDate.now()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void create_linkedToALoginAnotherEmployeeHas_throws() {
        when(employeeRepository.existsByAppUserId(4L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                new EmployeeRequest("Marisol", "Reyes", Department.HOUSEKEEPING, "Room Attendant", 4L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already linked");
    }

    @Test
    void update_keepingItsOwnLogin_isAllowed() {
        AppUser login = new AppUser();
        login.setId(4L);
        login.setEmail("housekeeper@gulfshore.test");
        Employee e = marisol();
        e.setAppUser(login);
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));
        when(userRepository.findById(4L)).thenReturn(Optional.of(login));

        assertThat(service.update(1L,
                new EmployeeRequest("Marisol", "Reyes", Department.HOUSEKEEPING, "Head Housekeeper", 4L)).position())
                .isEqualTo("Head Housekeeper");
    }
}
