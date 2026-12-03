package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.HousekeepingTask;
import com.gulfshore.pms.enums.TaskStatus;
import com.gulfshore.pms.enums.TaskType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HousekeepingTaskRepository extends JpaRepository<HousekeepingTask, Long> {

    @EntityGraph(attributePaths = {"room", "assignedTo"})
    Page<HousekeepingTask> findByScheduledFor(LocalDate date, Pageable pageable);

    @EntityGraph(attributePaths = {"room", "assignedTo"})
    Page<HousekeepingTask> findByScheduledForAndStatus(LocalDate date, TaskStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"room", "assignedTo"})
    List<HousekeepingTask> findByAssignedToAppUserEmailAndStatusIn(String email, Collection<TaskStatus> statuses);

    boolean existsByRoomIdAndTypeAndScheduledFor(Long roomId, TaskType type, LocalDate date);

    boolean existsByRoomIdAndTypeAndStatusNot(Long roomId, TaskType type, TaskStatus status);

    @Override
    @EntityGraph(attributePaths = {"room", "assignedTo"})
    Optional<HousekeepingTask> findById(Long id);
}
