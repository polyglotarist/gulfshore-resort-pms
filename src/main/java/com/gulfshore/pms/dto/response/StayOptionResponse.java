package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.RatePlan;

import java.math.BigDecimal;
import java.util.List;

/** A room type that fits the party, for the dates searched, with a price on every rate plan. */
public record StayOptionResponse(
        Long roomTypeId,
        String code,
        String name,
        String description,
        int maxOccupancy,
        int roomsLeft,
        long nights,
        List<RateQuote> rates) {

    /** total = roomTotal + tax, the same numbers the folio will show. */
    public record RateQuote(RatePlan ratePlan, boolean refundable, BigDecimal nightlyRate,
                            BigDecimal roomTotal, BigDecimal tax, BigDecimal total) {
    }
}
