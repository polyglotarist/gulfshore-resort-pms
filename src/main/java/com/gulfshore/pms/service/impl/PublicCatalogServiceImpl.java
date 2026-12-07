package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.config.BillingProperties;
import com.gulfshore.pms.dto.response.RoomTypeResponse;
import com.gulfshore.pms.dto.response.StayOptionResponse;
import com.gulfshore.pms.dto.response.StayOptionResponse.RateQuote;
import com.gulfshore.pms.entity.RoomType;
import com.gulfshore.pms.enums.RatePlan;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.repository.RoomTypeRepository;
import com.gulfshore.pms.service.PublicCatalogService;
import com.gulfshore.pms.service.RoomService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicCatalogServiceImpl implements PublicCatalogService {

    /** Longest stay the booking site sells; longer ones go through the front desk. */
    static final int MAX_NIGHTS = 30;

    private final RoomService roomService;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;
    private final BillingProperties billing;
    private final Clock clock;

    @Override
    public List<RoomTypeResponse> roomTypes() {
        return roomService.getRoomTypes().stream().sorted(Comparator.comparing(RoomTypeResponse::baseRate)).toList();
    }

    @Override
    public List<StayOptionResponse> search(LocalDate checkIn, LocalDate checkOut, int adults, int children) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1) {
            throw new BusinessRuleException("Check-out must be after check-in");
        }
        if (checkIn.isBefore(LocalDate.now(clock))) {
            throw new BusinessRuleException("Check-in cannot be in the past");
        }
        if (nights > MAX_NIGHTS) {
            throw new BusinessRuleException("Stays of more than " + MAX_NIGHTS + " nights are booked through the front desk");
        }
        if (adults < 1 || children < 0) {
            throw new BusinessRuleException("A booking needs at least one adult");
        }
        return roomTypeRepository.findAll().stream()
                .filter(type -> adults + children <= type.getMaxOccupancy())
                .sorted(Comparator.comparing(RoomType::getBaseRate))
                .map(type -> option(type, checkIn, checkOut, nights))
                .toList();
    }

    private StayOptionResponse option(RoomType type, LocalDate checkIn, LocalDate checkOut, long nights) {
        int roomsLeft = roomRepository.findAvailable(type.getId(), checkIn, checkOut,
                RoomStatus.OUT_OF_ORDER, ReservationStatus.ACTIVE).size();
        List<RateQuote> rates = Arrays.stream(RatePlan.values()).map(plan -> quote(plan, type, nights)).toList();
        return new StayOptionResponse(type.getId(), type.getCode(), type.getName(), type.getDescription(),
                type.getMaxOccupancy(), roomsLeft, nights, rates);
    }

    /** The same arithmetic as booking and the folio: nightly rate x nights, tax on the room total. */
    private RateQuote quote(RatePlan plan, RoomType type, long nights) {
        BigDecimal nightly = plan.nightlyRate(type.getBaseRate());
        BigDecimal roomTotal = nightly.multiply(BigDecimal.valueOf(nights));
        BigDecimal tax = roomTotal.multiply(billing.taxRate()).setScale(2, RoundingMode.HALF_UP);
        return new RateQuote(plan, plan.isRefundable(), nightly, roomTotal, tax, roomTotal.add(tax));
    }
}
