package com.gulfshore.pms.service.impl;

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
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.mapper.TaskMapper;
import com.gulfshore.pms.repository.EmployeeRepository;
import com.gulfshore.pms.repository.HousekeepingTaskRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.service.HousekeepingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HousekeepingServiceImpl implements HousekeepingService {

    private final HousekeepingTaskRepository taskRepository;
    private final RoomRepository roomRepository;
    private final EmployeeRepository employeeRepository;
    private final TaskMapper taskMapper;
    private final Clock clock;

    @Override
    @Transactional
    public TaskResponse createTask(Long roomId, TaskType type, TaskPriority priority, LocalDate date, String notes) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room", roomId));
        HousekeepingTask task = new HousekeepingTask();
        task.setRoom(room);
        task.setType(type);
        task.setPriority(priority);
        task.setStatus(TaskStatus.PENDING);
        task.setScheduledFor(date);
        task.setNotes(notes);
        HousekeepingTask saved = taskRepository.save(task);
        log.info("Housekeeping task {} {} created for room {}", saved.getId(), type, room.getNumber());
        return taskMapper.toResponse(saved);
    }

    @Override
    public Page<TaskResponse> getTasks(LocalDate date, TaskStatus status, Pageable pageable) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        Page<HousekeepingTask> page = status == null
                ? taskRepository.findByScheduledFor(day, pageable)
                : taskRepository.findByScheduledForAndStatus(day, status, pageable);
        return page.map(taskMapper::toResponse);
    }

    @Override
    public List<TaskResponse> getMyOpenTasks(String email) {
        return taskRepository.findByAssignedToAppUserEmailAndStatusIn(email,
                        List.of(TaskStatus.PENDING, TaskStatus.IN_PROGRESS))
                .stream()
                .sorted(Comparator.comparing(HousekeepingTask::getPriority).reversed())
                .map(taskMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public TaskResponse assign(Long taskId, Long employeeId) {
        HousekeepingTask task = findTask(taskId);
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        if (!employee.isActive() || employee.getDepartment() != Department.HOUSEKEEPING) {
            throw new BusinessRuleException("Tasks can only be assigned to active housekeeping staff");
        }
        task.setAssignedTo(employee);
        return taskMapper.toResponse(task);
    }

    @Override
    @Transactional
    public TaskResponse start(Long taskId) {
        return moveTo(findTask(taskId), TaskStatus.IN_PROGRESS);
    }

    @Override
    @Transactional
    public TaskResponse complete(Long taskId) {
        HousekeepingTask task = findTask(taskId);
        task.setCompletedAt(clock.instant());
        return moveTo(task, TaskStatus.DONE);
    }

    @Override
    @Transactional
    public TaskResponse inspect(Long taskId) {
        HousekeepingTask task = findTask(taskId);
        TaskResponse response = moveTo(task, TaskStatus.INSPECTED);
        Room room = task.getRoom();
        // Only the task that made the room unsellable can make it sellable again.
        // Stayover and turndown tasks are for a guest who is (or was) in the room; they never change its status.
        boolean releasesRoom = switch (task.getType()) {
            case DEPARTURE_CLEAN -> room.getStatus() == RoomStatus.VACANT_DIRTY;
            case MAINTENANCE -> room.getStatus() == RoomStatus.OUT_OF_ORDER;
            case STAYOVER, TURNDOWN -> false;
        };
        if (releasesRoom) {
            if (taskRepository.existsByRoomIdAndTypeAndStatusNot(room.getId(), TaskType.MAINTENANCE, TaskStatus.INSPECTED)) {
                room.setStatus(RoomStatus.OUT_OF_ORDER);
                log.info("Room {} is clean but still has open maintenance; kept out of order", room.getNumber());
            } else {
                room.setStatus(RoomStatus.VACANT_CLEAN);
                log.info("Room {} inspected and ready to sell", room.getNumber());
            }
        }
        return response;
    }

    @Override
    @Transactional
    public TaskResponse reportMaintenance(Long roomId, String notes) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room", roomId));
        if (room.getStatus() != RoomStatus.OCCUPIED) {
            room.setStatus(RoomStatus.OUT_OF_ORDER);
        }
        log.warn("Maintenance reported for room {}", room.getNumber());
        return createTask(roomId, TaskType.MAINTENANCE, TaskPriority.HIGH, LocalDate.now(clock), notes);
    }

    private TaskResponse moveTo(HousekeepingTask task, TaskStatus next) {
        if (!task.getStatus().canMoveTo(next)) {
            throw new BusinessRuleException("Task " + task.getId() + " can't go from " + task.getStatus() + " to " + next);
        }
        task.setStatus(next);
        log.info("Task {} for room {} is now {}", task.getId(), task.getRoom().getNumber(), next);
        return taskMapper.toResponse(task);
    }

    private HousekeepingTask findTask(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Housekeeping task", id));
    }
}
