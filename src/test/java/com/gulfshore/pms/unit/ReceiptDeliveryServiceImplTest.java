package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.SendReceiptRequest;
import com.gulfshore.pms.dto.response.OrderLineResponse;
import com.gulfshore.pms.dto.response.ReceiptResponse;
import com.gulfshore.pms.dto.response.ReceiptSentResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.entity.RoomServiceOrder;
import com.gulfshore.pms.enums.OrderSettlement;
import com.gulfshore.pms.enums.ReceiptChannel;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.integration.MessageGateway;
import com.gulfshore.pms.repository.RoomServiceOrderRepository;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.service.impl.ReceiptDeliveryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReceiptDeliveryServiceImplTest {

    private static final Instant DELIVERED = Instant.parse("2026-12-07T19:25:00Z");

    @Mock RoomServiceOrderRepository orderRepository;
    @Mock DiningService diningService;
    @Mock MessageGateway gateway;

    private final Guest guest = new Guest();
    private ReceiptDeliveryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ReceiptDeliveryServiceImpl(orderRepository, diningService, gateway,
                Clock.fixed(DELIVERED, ZoneId.of("America/New_York")));
        guest.setEmail("amelia.hart@example.com");
        guest.setPhone("+1 239 555 0142");
        Reservation stay = new Reservation();
        stay.setGuest(guest);
        RoomServiceOrder order = new RoomServiceOrder();
        order.setReservation(stay);
        lenient().when(orderRepository.findById(9L)).thenReturn(Optional.of(order));
        lenient().when(diningService.receipt(9L)).thenReturn(receipt(OrderSettlement.CARD, "MOCK-1234ABCD"));
    }

    @Test
    void email_goesToTheProfileAddress_itemised_inResortTime() {
        when(gateway.simulated()).thenReturn(true);

        ReceiptSentResponse sent = service.send(9L, new SendReceiptRequest(ReceiptChannel.EMAIL, " "));

        verify(gateway).sendEmail("amelia.hart@example.com", "Your Gulfshore Resort receipt RS-000009", sent.message());
        assertThat(sent.message()).contains("2 x Key Lime Pie: $28.00\n", "Dec 7, 2026, 2:25", "Tax: $3.22", "Total: $31.22",
                "Paid by card. Ref MOCK-1234ABCD.");
        assertThat(sent.sentTo()).isEqualTo("a•••@example.com");
        assertThat(sent.simulated()).isTrue();
    }

    @Test
    void text_isOneShortLine_toTheProfileNumber() {
        when(diningService.receipt(9L)).thenReturn(receipt(OrderSettlement.ROOM_CHARGE, null));

        ReceiptSentResponse sent = service.send(9L, new SendReceiptRequest(ReceiptChannel.SMS, null));

        verify(gateway).sendText("+12395550142", sent.message());
        assertThat(sent.message()).isEqualTo("Gulfshore Resort receipt RS-000009: room service, room 412, "
                + "total $31.22 incl. $3.22 tax. Charged to your room, payable at check-out.");
        assertThat(sent.sentTo()).isEqualTo("••• 0142");
    }

    @Test
    void anotherAddress_winsOverTheProfile() {
        service.send(9L, new SendReceiptRequest(ReceiptChannel.EMAIL, " office@example.com "));

        verify(gateway).sendEmail(eq("office@example.com"), anyString(), anyString());
    }

    @ParameterizedTest
    @CsvSource({"(239) 555-0142,+12395550142", "1 239 555 0142,+12395550142", "+44 7700 900123,+447700900123"})
    void numbers_areSentInInternationalFormat(String typed, String expected) {
        service.send(9L, new SendReceiptRequest(ReceiptChannel.SMS, typed));

        verify(gateway).sendText(eq(expected), anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"555-0142", "call me", "07700 900123"})
    void anInvalidNumber_isRefused(String typed) {
        assertRefused(new SendReceiptRequest(ReceiptChannel.SMS, typed), "not a valid mobile number");
    }

    @ParameterizedTest
    @ValueSource(strings = {"amelia", "amelia@example", "a@example.com,b@example.com", "a@example.com\nBcc: b@example.com"})
    void anInvalidEmail_orMoreThanOne_isRefused(String typed) {
        assertRefused(new SendReceiptRequest(ReceiptChannel.EMAIL, typed), "not a valid email address");
    }

    @Test
    void aProfileWithoutContactDetails_asksForThem() {
        guest.setPhone(null);
        guest.setAnonymised(true);

        assertRefused(new SendReceiptRequest(ReceiptChannel.SMS, null), "no mobile number");
        assertRefused(new SendReceiptRequest(ReceiptChannel.EMAIL, null), "no email address");
    }

    private void assertRefused(SendReceiptRequest request, String reason) {
        assertThatThrownBy(() -> service.send(9L, request)).isInstanceOf(BusinessRuleException.class).hasMessageContaining(reason);
        verifyNoInteractions(gateway);
    }

    private static ReceiptResponse receipt(OrderSettlement settlement, String ref) {
        return new ReceiptResponse("RS-000009", 9L, "Amelia Hart", "412", "GSABC12345", DELIVERED.minusSeconds(1500), DELIVERED,
                List.of(new OrderLineResponse("Key Lime Pie", 2, new BigDecimal("14.00"), new BigDecimal("28.00"))),
                new BigDecimal("28.00"), new BigDecimal("3.22"), new BigDecimal("31.22"), "USD", settlement, ref);
    }
}
