package com.gulfshore.pms.unit;

import com.gulfshore.pms.config.BillingProperties;
import com.gulfshore.pms.dto.request.PaymentRequest;
import com.gulfshore.pms.dto.request.PostChargeRequest;
import com.gulfshore.pms.dto.response.FolioResponse;
import com.gulfshore.pms.entity.Folio;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.FolioStatus;
import com.gulfshore.pms.enums.PaymentMethod;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.PaymentDeclinedException;
import com.gulfshore.pms.integration.PaymentGateway;
import com.gulfshore.pms.integration.PaymentResult;
import com.gulfshore.pms.mapper.FolioMapper;
import com.gulfshore.pms.repository.FolioRepository;
import com.gulfshore.pms.service.impl.FolioServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FolioServiceImplTest {

    @Mock FolioRepository folioRepository;
    @Mock PaymentGateway paymentGateway;
    FolioServiceImpl service;
    Folio folio;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-01T10:00:00Z"), ZoneOffset.UTC);
        service = new FolioServiceImpl(folioRepository, paymentGateway, Mappers.getMapper(FolioMapper.class),
                new BillingProperties(new BigDecimal("0.115"), "USD"), clock);
        folio = new Folio();
        folio.setId(1L);
        folio.setStatus(FolioStatus.OPEN);
        folio.setCurrency("USD");
        folio.setReservation(new Reservation());
    }

    @Test
    void postCharge_addsTaxRoundedToTheCent() {
        when(folioRepository.findById(1L)).thenReturn(Optional.of(folio));

        FolioResponse response = service.postCharge(1L,
                new PostChargeRequest(ChargeOutlet.MINIBAR, "Champagne", new BigDecimal("85.00")));

        assertThat(response.charges().getFirst().taxAmount()).isEqualByComparingTo("9.78");
        assertThat(response.balance()).isEqualByComparingTo("94.78");
    }

    @Test
    void penalty_isNotTaxed() {
        when(folioRepository.findByReservationId(9L)).thenReturn(Optional.of(folio));

        service.postCharge(9L, ChargeOutlet.PENALTY, "Late cancellation fee", new BigDecimal("389.00"));

        assertThat(folio.balance()).isEqualByComparingTo("389.00");
    }

    @Test
    void pay_withApprovedCard_reducesBalance() {
        when(folioRepository.findById(1L)).thenReturn(Optional.of(folio));
        service.postCharge(1L, new PostChargeRequest(ChargeOutlet.ROOM, "Room", new BigDecimal("100.00")));
        when(paymentGateway.charge(any(), any(), eq("tok_visa")))
                .thenReturn(new PaymentResult(true, "MOCK-1", "Approved"));

        FolioResponse response = service.pay(1L,
                new PaymentRequest(PaymentMethod.CARD, new BigDecimal("111.50"), "tok_visa"));

        assertThat(response.balance()).isEqualByComparingTo("0");
        assertThat(response.payments().getFirst().transactionRef()).isEqualTo("MOCK-1");
    }

    @Test
    void chargeAndPayForAReservation_returnTheChargeWithTax_andThePaymentWithItsReference() {
        when(folioRepository.findByReservationId(9L)).thenReturn(Optional.of(folio));
        when(paymentGateway.charge(any(), any(), eq("tok_visa"))).thenReturn(new PaymentResult(true, "MOCK-7", "Approved"));

        var charge = service.postCharge(9L, ChargeOutlet.ROOM_SERVICE, "Room service order #9", new BigDecimal("64.00"));
        var payment = service.payForReservation(9L, new PaymentRequest(PaymentMethod.CARD, new BigDecimal("71.36"), "tok_visa"));

        assertThat(charge.taxAmount()).isEqualByComparingTo("7.36");
        assertThat(payment.transactionRef()).isEqualTo("MOCK-7");
        assertThat(payment.amount()).isEqualByComparingTo("71.36");
        assertThat(folio.balance()).isEqualByComparingTo("0");
    }

    @Test
    void pay_withCash_skipsTheGateway() {
        when(folioRepository.findById(1L)).thenReturn(Optional.of(folio));
        service.postCharge(1L, new PostChargeRequest(ChargeOutlet.RESTAURANT, "Dinner", new BigDecimal("40.00")));

        FolioResponse response = service.pay(1L, new PaymentRequest(PaymentMethod.CASH, new BigDecimal("20.00"), null));

        assertThat(response.balance()).isEqualByComparingTo("24.60");
        assertThat(response.payments().getFirst().transactionRef()).startsWith("CASH-");
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void pay_whenDeclined_throws() {
        when(folioRepository.findById(1L)).thenReturn(Optional.of(folio));
        service.postCharge(1L, new PostChargeRequest(ChargeOutlet.ROOM, "Room", new BigDecimal("100.00")));
        when(paymentGateway.charge(any(), any(), eq("tok_decline")))
                .thenReturn(new PaymentResult(false, null, "Card declined by issuer"));

        assertThatThrownBy(() -> service.pay(1L,
                new PaymentRequest(PaymentMethod.CARD, new BigDecimal("10.00"), "tok_decline")))
                .isInstanceOf(PaymentDeclinedException.class);
        assertThat(folio.getPayments()).isEmpty();
    }

    @Test
    void pay_moreThanBalance_throws() {
        when(folioRepository.findById(1L)).thenReturn(Optional.of(folio));

        assertThatThrownBy(() -> service.pay(1L,
                new PaymentRequest(PaymentMethod.CASH, new BigDecimal("10.00"), null)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void settledFolio_rejectsCharges() {
        folio.setStatus(FolioStatus.SETTLED);
        when(folioRepository.findById(1L)).thenReturn(Optional.of(folio));

        assertThatThrownBy(() -> service.postCharge(1L,
                new PostChargeRequest(ChargeOutlet.MINIBAR, "Water", new BigDecimal("5.00"))))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void openFor_createsAnOpenFolioInTheHotelCurrency() {
        Reservation reservation = new Reservation();

        service.openFor(reservation);

        ArgumentCaptor<Folio> saved = ArgumentCaptor.forClass(Folio.class);
        verify(folioRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(FolioStatus.OPEN);
        assertThat(saved.getValue().getCurrency()).isEqualTo("USD");
        assertThat(saved.getValue().getReservation()).isSameAs(reservation);
    }

    @Test
    void settle_thenBalanceOf_stillReadable() {
        when(folioRepository.findByReservationId(9L)).thenReturn(Optional.of(folio));

        service.settle(9L);

        assertThat(folio.getStatus()).isEqualTo(FolioStatus.SETTLED);
        assertThat(service.balanceOf(9L)).isEqualByComparingTo("0");
    }
}
