package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.response.TaskResponse;
import com.gulfshore.pms.entity.Employee;
import com.gulfshore.pms.entity.HousekeepingTask;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.enums.Department;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.enums.TaskPriority;
import com.gulfshore.pms.enums.TaskStatus;
import com.gulfshore.pms.enums.TaskType;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.mapper.TaskMapper;
import com.gulfshore.pms.repository.EmployeeRepository;
import com.gulfshore.pms.repository.HousekeepingTaskRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.service.impl.HousekeepingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HousekeepingServiceImplTest {

    @Mock HousekeepingTaskRepository taskRepository;
    @Mock RoomRepository roomRepository;
    @Mock EmployeeRepository employeeRepository;
    HousekeepingServiceImpl service;
    Room room;
    HousekeepingTask task;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-01T10:00:00Z"), ZoneOffset.UTC);
        service = new HousekeepingServiceImpl(taskRepository, roomRepository, employeeRepository,
                Mappers.getMapper(TaskMapper.class), clock);
        room = new Room();
        room.setId(101L);
        room.setNumber("101");
        room.setStatus(RoomStatus.VACANT_DIRTY);
        task = new HousekeepingTask();
        task.setId(1L);
        task.setRoom(room);
        task.setType(TaskType.DEPARTURE_CLEAN);
        task.setStatus(TaskStatus.PENDING);
    }

    @Test
    void fullCycle_endsWithCleanRoom() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));

        service.start(1L);
        service.complete(1L);
        TaskResponse response = service.inspect(1L);

        assertThat(response.status()).isEqualTo(TaskStatus.INSPECTED);
        assertThat(task.getCompletedAt()).isNotNull();
        assertThat(room.getStatus()).isEqualTo(RoomStatus.VACANT_CLEAN);
    }

    @Test
    void skippingSteps_isRejected() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> service.inspect(1L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void assign_toNonHousekeeper_isRejected() {
        Employee chef = new Employee();
        chef.setDepartment(Department.FOOD_AND_BEVERAGE);
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(employeeRepository.findById(9L)).thenReturn(Optional.of(chef));

        assertThatThrownBy(() -> service.assign(1L, 9L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void assign_toActiveHousekeeper_setsAssignee() {
        Employee marisol = new Employee();
        marisol.setId(4L);
        marisol.setFirstName("Marisol");
        marisol.setLastName("Reyes");
        marisol.setDepartment(Department.HOUSEKEEPING);
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(employeeRepository.findById(4L)).thenReturn(Optional.of(marisol));

        assertThat(service.assign(1L, 4L).assignedToName()).isEqualTo("Marisol Reyes");
    }

    @Test
    void reportMaintenance_takesRoomOutOfOrder() {
        when(roomRepository.findById(101L)).thenReturn(Optional.of(room));
        when(taskRepository.save(any(HousekeepingTask.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskResponse response = service.reportMaintenance(101L, "Leak");

        assertThat(room.getStatus()).isEqualTo(RoomStatus.OUT_OF_ORDER);
        assertThat(response.type()).isEqualTo(TaskType.MAINTENANCE);
        assertThat(response.priority()).isEqualTo(TaskPriority.HIGH);
    }

    @Test
    void reportMaintenance_inOccupiedRoom_leavesItOccupied() {
        room.setStatus(RoomStatus.OCCUPIED);
        when(roomRepository.findById(101L)).thenReturn(Optional.of(room));
        when(taskRepository.save(any(HousekeepingTask.class))).thenAnswer(inv -> inv.getArgument(0));

        service.reportMaintenance(101L, "Dripping tap");

        assertThat(room.getStatus()).isEqualTo(RoomStatus.OCCUPIED);
    }

    @Test
    void myOpenTasks_highestPriorityFirst() {
        HousekeepingTask low = new HousekeepingTask();
        low.setRoom(room);
        low.setPriority(TaskPriority.LOW);
        HousekeepingTask high = new HousekeepingTask();
        high.setRoom(room);
        high.setPriority(TaskPriority.HIGH);
        when(taskRepository.findByAssignedToAppUserEmailAndStatusIn(eq("housekeeper@gulfshore.test"), any()))
                .thenReturn(List.of(low, high));

        assertThat(service.getMyOpenTasks("housekeeper@gulfshore.test"))
                .extracting(TaskResponse::priority).containsExactly(TaskPriority.HIGH, TaskPriority.LOW);
    }

    private void inspectFromPending() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        service.start(1L);
        service.complete(1L);
        service.inspect(1L);
    }

    @Test
    void inspectingATurndown_afterTheGuestLeft_doesNotMarkTheRoomClean() {
        task.setType(TaskType.TURNDOWN);

        inspectFromPending();

        assertThat(room.getStatus()).isEqualTo(RoomStatus.VACANT_DIRTY);
    }

    @Test
    void inspectingADepartureClean_withOpenMaintenance_keepsTheRoomOutOfOrder() {
        when(taskRepository.existsByRoomIdAndTypeAndStatusNot(101L, TaskType.MAINTENANCE, TaskStatus.INSPECTED))
                .thenReturn(true);

        inspectFromPending();

        assertThat(room.getStatus()).isEqualTo(RoomStatus.OUT_OF_ORDER);
    }

    @Test
    void inspectingADepartureClean_whenANewGuestIsIn_leavesTheRoomOccupied() {
        room.setStatus(RoomStatus.OCCUPIED);

        inspectFromPending();

        assertThat(room.getStatus()).isEqualTo(RoomStatus.OCCUPIED);
    }

    @Test
    void inspectingTheLastMaintenanceTask_putsTheRoomBackOnSale() {
        task.setType(TaskType.MAINTENANCE);
        room.setStatus(RoomStatus.OUT_OF_ORDER);

        inspectFromPending();

        assertThat(room.getStatus()).isEqualTo(RoomStatus.VACANT_CLEAN);
    }

    @Test
    void inspectingADepartureClean_onAnOutOfOrderRoom_doesNotPutItBackOnSale() {
        room.setStatus(RoomStatus.OUT_OF_ORDER);

        inspectFromPending();

        assertThat(room.getStatus()).isEqualTo(RoomStatus.OUT_OF_ORDER);
    }

    @Test
    void getTasks_withoutDate_meansToday_andFiltersByStatus() {
        when(taskRepository.findByScheduledForAndStatus(LocalDate.of(2026, 10, 1), TaskStatus.PENDING, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(task)));

        assertThat(service.getTasks(null, TaskStatus.PENDING, Pageable.unpaged()).getContent())
                .extracting(TaskResponse::roomNumber).containsExactly("101");
    }
}
