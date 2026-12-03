package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.RoomStatus;

import java.time.LocalDate;
import java.util.List;

/** The front desk's day: who is arriving, who is leaving, and who is staying on. */
public record FrontDeskBoardResponse(
        LocalDate date,
        List<Entry> arrivals,
        List<Entry> departures,
        List<Entry> inHouse) {

    /** A reservation with its room's current status (an arrival can only check in to a VACANT_CLEAN room). */
    public record Entry(ReservationResponse reservation, RoomStatus roomStatus) {
    }
}
