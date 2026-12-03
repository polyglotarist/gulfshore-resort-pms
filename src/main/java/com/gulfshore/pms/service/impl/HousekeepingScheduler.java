package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.enums.TaskPriority;
import com.gulfshore.pms.enums.TaskType;
import com.gulfshore.pms.repository.HousekeepingTaskRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.service.HousekeepingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class HousekeepingScheduler {

    private final RoomRepository roomRepository;
    private final HousekeepingTaskRepository taskRepository;
    private final HousekeepingService housekeepingService;
    private final Clock clock;

    @Scheduled(cron = "0 0 8 * * *")
    public void createStayoverTasks() {
        createForOccupiedRooms(TaskType.STAYOVER, TaskPriority.NORMAL);
    }

    @Scheduled(cron = "0 0 18 * * *")
    public void createTurndownTasks() {
        createForOccupiedRooms(TaskType.TURNDOWN, TaskPriority.LOW);
    }

    void createForOccupiedRooms(TaskType type, TaskPriority priority) {
        LocalDate today = LocalDate.now(clock);
        int created = 0;
        for (Room room : roomRepository.findByStatus(RoomStatus.OCCUPIED)) {
            if (!taskRepository.existsByRoomIdAndTypeAndScheduledFor(room.getId(), type, today)) {
                housekeepingService.createTask(room.getId(), type, priority, today, null);
                created++;
            }
        }
        log.info("Scheduler created {} {} tasks", created, type);
    }
}
