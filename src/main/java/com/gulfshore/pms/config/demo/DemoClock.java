package com.gulfshore.pms.config.demo;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * The system clock, which {@link DemoDataSeeder} can move back in time while it replays the past few days
 * through the real services (they refuse a check-in date in the past). It keeps ticking while moved, and
 * once the seeder is done it is the system clock again. Only exists when demo data is switched on.
 */
public class DemoClock extends Clock {

    private final Clock system;
    private volatile Duration offset = Duration.ZERO;

    public DemoClock(Clock system) {
        this.system = system;
    }

    /** From now on the clock reads this day and time (and keeps ticking). */
    public void travelTo(LocalDate day, LocalTime time) {
        offset = Duration.between(system.instant(), day.atTime(time).atZone(getZone()).toInstant());
    }

    public void backToNow() {
        offset = Duration.ZERO;
    }

    public LocalDate realToday() {
        return LocalDate.now(system);
    }

    @Override
    public ZoneId getZone() {
        return system.getZone();
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.offset(system.withZone(zone), offset);
    }

    @Override
    public Instant instant() {
        return system.instant().plus(offset);
    }
}
