package com.gulfshore.pms.enums;

/** How a room service order is paid when it's delivered. Every order is posted to the folio either way. */
public enum OrderSettlement {
    /** Added to the bill, paid at check-out. */
    ROOM_CHARGE,
    /** Paid at the door by card; the payment is on the folio straight away. */
    CARD,
    /** Paid at the door in cash. */
    CASH
}
