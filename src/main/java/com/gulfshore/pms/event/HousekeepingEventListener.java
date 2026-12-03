package com.gulfshore.pms.event;

import com.gulfshore.pms.enums.TaskPriority;
import com.gulfshore.pms.enums.TaskType;
import com.gulfshore.pms.service.HousekeepingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.LocalDate;

@Component
@RequiredArgsConstructor
public class HousekeepingEventListener {

    private final HousekeepingService housekeepingService;
    private final Clock clock;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onGuestCheckedOut(GuestCheckedOutEvent event) {
        housekeepingService.createTask(event.roomId(), TaskType.DEPARTURE_CLEAN, TaskPriority.HIGH,
                LocalDate.now(clock), "Guest departed");
    }
}
