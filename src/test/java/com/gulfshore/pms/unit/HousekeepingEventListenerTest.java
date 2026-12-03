package com.gulfshore.pms.unit;

import com.gulfshore.pms.enums.TaskPriority;
import com.gulfshore.pms.enums.TaskType;
import com.gulfshore.pms.event.GuestCheckedOutEvent;
import com.gulfshore.pms.event.HousekeepingEventListener;
import com.gulfshore.pms.service.HousekeepingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class HousekeepingEventListenerTest {

    @Mock HousekeepingService housekeepingService;

    @Test
    void checkOut_createsHighPriorityDepartureClean() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-01T10:00:00Z"), ZoneOffset.UTC);
        HousekeepingEventListener listener = new HousekeepingEventListener(housekeepingService, clock);

        listener.onGuestCheckedOut(new GuestCheckedOutEvent(5L, 101L));

        verify(housekeepingService).createTask(101L, TaskType.DEPARTURE_CLEAN, TaskPriority.HIGH,
                LocalDate.of(2026, 10, 1), "Guest departed");
    }
}
