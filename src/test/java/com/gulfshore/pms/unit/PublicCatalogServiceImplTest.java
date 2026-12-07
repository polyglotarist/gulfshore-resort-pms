package com.gulfshore.pms.unit;

import com.gulfshore.pms.config.BillingProperties;
import com.gulfshore.pms.dto.response.StayOptionResponse;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.entity.RoomType;
import com.gulfshore.pms.enums.RatePlan;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.repository.RoomTypeRepository;
import com.gulfshore.pms.service.RoomService;
import com.gulfshore.pms.service.impl.PublicCatalogServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicCatalogServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    @Mock RoomService roomService;
    @Mock RoomTypeRepository roomTypeRepository;
    @Mock RoomRepository roomRepository;
    PublicCatalogServiceImpl catalog;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-07T15:00:00Z"), ZoneId.of("UTC"));
        catalog = new PublicCatalogServiceImpl(roomService, roomTypeRepository, roomRepository,
                new BillingProperties(new BigDecimal("0.115"), "USD"), clock);
    }

    @Test
    void search_quotesEveryRatePlanLikeTheFolio_cheapestTypeFirst_onlyTypesThatFit() {
        when(roomTypeRepository.findAll()).thenReturn(List.of(type(3, "BVS", 3, "689.00"), type(1, "GVK", 2, "389.00"), type(2, "BDQ", 4, "429.00")));
        when(roomRepository.findAvailable(eq(2L), any(), any(), any(), any())).thenReturn(List.of(new Room(), new Room()));
        when(roomRepository.findAvailable(eq(3L), any(), any(), any(), any())).thenReturn(List.of());

        // three adults: the Gulf View King (sleeps 2) is left out
        List<StayOptionResponse> options = catalog.search(TODAY.plusDays(3), TODAY.plusDays(6), 3, 0);

        assertThat(options).extracting(StayOptionResponse::code).containsExactly("BDQ", "BVS");
        StayOptionResponse bdq = options.getFirst();
        assertThat(bdq.roomsLeft()).isEqualTo(2);
        assertThat(bdq.nights()).isEqualTo(3);
        StayOptionResponse.RateQuote nonRefundable = bdq.rates().stream().filter(r -> r.ratePlan() == RatePlan.NON_REFUNDABLE).findFirst().orElseThrow();
        // 429.00 x 0.90 = 386.10 a night; 3 nights 1158.30; tax 11.5% = 133.2045 -> 133.20; total 1291.50
        assertThat(nonRefundable.nightlyRate()).isEqualByComparingTo("386.10");
        assertThat(nonRefundable.roomTotal()).isEqualByComparingTo("1158.30");
        assertThat(nonRefundable.tax()).isEqualByComparingTo("133.20");
        assertThat(nonRefundable.total()).isEqualByComparingTo("1291.50");
        assertThat(nonRefundable.refundable()).isFalse();
        assertThat(options.get(1).roomsLeft()).isZero();
    }

    @Test
    void search_refusesBadDates() {
        assertThatThrownBy(() -> catalog.search(TODAY.plusDays(2), TODAY.plusDays(2), 2, 0)).hasMessage("Check-out must be after check-in");
        assertThatThrownBy(() -> catalog.search(TODAY.minusDays(1), TODAY.plusDays(2), 2, 0)).hasMessage("Check-in cannot be in the past");
        assertThatThrownBy(() -> catalog.search(TODAY, TODAY.plusDays(31), 2, 0)).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("front desk");
        assertThatThrownBy(() -> catalog.search(TODAY, TODAY.plusDays(1), 0, 2)).hasMessage("A booking needs at least one adult");
    }

    private static RoomType type(long id, String code, int max, String rate) {
        RoomType t = new RoomType();
        t.setId(id);
        t.setCode(code);
        t.setName(code);
        t.setMaxOccupancy(max);
        t.setBaseRate(new BigDecimal(rate));
        return t;
    }
}
