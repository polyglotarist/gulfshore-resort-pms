package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.enums.TaskPriority;
import com.gulfshore.pms.enums.TaskType;
import com.gulfshore.pms.repository.HousekeepingTaskRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.service.HousekeepingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HousekeepingSchedulerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 1);

    @Mock RoomRepository roomRepository;
    @Mock HousekeepingTaskRepository taskRepository;
    @Mock HousekeepingService housekeepingService;

    private HousekeepingScheduler scheduler() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-01T08:00:00Z"), ZoneOffset.UTC);
        return new HousekeepingScheduler(roomRepository, taskRepository, housekeepingService, clock);
    }

    private Room room(long id) {
        Room r = new Room();
        r.setId(id);
        return r;
    }

    @Test
    void stayover_createsATaskPerOccupiedRoom_skippingOnesAlreadyCreatedToday() {
        when(roomRepository.findByStatus(RoomStatus.OCCUPIED)).thenReturn(List.of(room(101L), room(102L)));
        when(taskRepository.existsByRoomIdAndTypeAndScheduledFor(101L, TaskType.STAYOVER, TODAY)).thenReturn(false);
        when(taskRepository.existsByRoomIdAndTypeAndScheduledFor(102L, TaskType.STAYOVER, TODAY)).thenReturn(true);

        scheduler().createStayoverTasks();

        verify(housekeepingService).createTask(101L, TaskType.STAYOVER, TaskPriority.NORMAL, TODAY, null);
        verify(housekeepingService, never()).createTask(eq(102L), any(), any(), any(), any());
    }

    @Test
    void turndown_isLowPriority() {
        when(roomRepository.findByStatus(RoomStatus.OCCUPIED)).thenReturn(List.of(room(101L)));

        scheduler().createTurndownTasks();

        verify(housekeepingService).createTask(101L, TaskType.TURNDOWN, TaskPriority.LOW, TODAY, null);
    }

    @Test
    void noOccupiedRooms_createsNothing() {
        when(roomRepository.findByStatus(RoomStatus.OCCUPIED)).thenReturn(List.of());

        scheduler().createStayoverTasks();

        verify(housekeepingService, never()).createTask(anyLong(), any(), any(), any(), any());
    }
}
