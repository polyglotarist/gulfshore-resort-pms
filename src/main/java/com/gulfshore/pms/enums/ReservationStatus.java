package com.gulfshore.pms.enums;

import java.util.List;

public enum ReservationStatus {
    CONFIRMED, CHECKED_IN, CHECKED_OUT, CANCELLED, NO_SHOW;

    public static final List<ReservationStatus> ACTIVE = List.of(CONFIRMED, CHECKED_IN);
}
