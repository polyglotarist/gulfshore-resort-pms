package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.response.PaymentResponse;
import com.gulfshore.pms.dto.response.ChargeResponse;
import com.gulfshore.pms.config.BillingProperties;
import com.gulfshore.pms.dto.request.PaymentRequest;
import com.gulfshore.pms.dto.request.PostChargeRequest;
import com.gulfshore.pms.dto.response.FolioResponse;
import com.gulfshore.pms.entity.Charge;
import com.gulfshore.pms.entity.Folio;
import com.gulfshore.pms.entity.Payment;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.FolioStatus;
import com.gulfshore.pms.enums.PaymentMethod;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.PaymentDeclinedException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.integration.PaymentGateway;
import com.gulfshore.pms.integration.PaymentResult;
import com.gulfshore.pms.mapper.FolioMapper;
import com.gulfshore.pms.repository.FolioRepository;
import com.gulfshore.pms.service.FolioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FolioServiceImpl implements FolioService {

    private final FolioRepository folioRepository;
    private final PaymentGateway paymentGateway;
    private final FolioMapper folioMapper;
    private final BillingProperties billing;
    private final Clock clock;

    @Override
    public FolioResponse getById(Long folioId) {
        return folioMapper.toResponse(find(folioId));
    }

    @Override
    public FolioResponse getByReservation(Long reservationId) {
        return folioMapper.toResponse(findByReservation(reservationId));
    }

    @Override
    @Transactional
    public FolioResponse postCharge(Long folioId, PostChargeRequest request) {
        Folio folio = find(folioId);
        addCharge(folio, request.outlet(), request.description(), request.amount());
        folioRepository.flush();
        return folioMapper.toResponse(folio);
    }

    @Override
    @Transactional
    public ChargeResponse postCharge(Long reservationId, ChargeOutlet outlet, String description, BigDecimal amount) {
        return folioMapper.toResponse(addCharge(findByReservation(reservationId), outlet, description, amount));
    }

    @Override
    @Transactional
    public FolioResponse pay(Long folioId, PaymentRequest request) {
        Folio folio = find(folioId);
        take(folio, request);
        return folioMapper.toResponse(folio);
    }

    @Override
    @Transactional
    public PaymentResponse payForReservation(Long reservationId, PaymentRequest request) {
        return folioMapper.toResponse(take(findByReservation(reservationId), request));
    }

    private Payment take(Folio folio, PaymentRequest request) {
        Long folioId = folio.getId();
        ensureOpen(folio);
        if (request.amount().compareTo(folio.balance()) > 0) {
            throw new BusinessRuleException("Payment exceeds the balance of " + folio.balance());
        }
        PaymentResult result = request.method() == PaymentMethod.CASH
                ? new PaymentResult(true, "CASH-" + clock.millis(), "Cash received")
                : paymentGateway.charge(request.amount(), folio.getCurrency(), request.cardToken());
        if (!result.approved()) {
            log.warn("Payment declined on folio {}: {}", folioId, result.message());
            throw new PaymentDeclinedException(result.message());
        }
        Payment payment = new Payment();
        payment.setMethod(request.method());
        payment.setAmount(request.amount());
        payment.setTransactionRef(result.transactionRef());
        payment.setPaidAt(clock.instant());
        folio.addPayment(payment);
        log.info("Payment {} of {} on folio {}", result.transactionRef(), request.amount(), folioId);
        folioRepository.flush();
        return payment;
    }

    @Override
    @Transactional
    public void openFor(Reservation reservation) {
        Folio folio = new Folio();
        folio.setReservation(reservation);
        folio.setStatus(FolioStatus.OPEN);
        folio.setCurrency(billing.currency());
        folioRepository.save(folio);
    }

    @Override
    public BigDecimal balanceOf(Long reservationId) {
        return findByReservation(reservationId).balance();
    }

    @Override
    @Transactional
    public void settle(Long reservationId) {
        findByReservation(reservationId).setStatus(FolioStatus.SETTLED);
    }

    private Charge addCharge(Folio folio, ChargeOutlet outlet, String description, BigDecimal amount) {
        ensureOpen(folio);
        BigDecimal tax = outlet.isTaxable()
                ? amount.multiply(billing.taxRate()).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        Charge charge = new Charge();
        charge.setOutlet(outlet);
        charge.setDescription(description);
        charge.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        charge.setTaxAmount(tax);
        charge.setPostedAt(clock.instant());
        folio.addCharge(charge);
        log.info("Charge {} {} + tax {} posted to folio {}", outlet, charge.getAmount(), tax, folio.getId());
        return charge;
    }

    private void ensureOpen(Folio folio) {
        if (folio.getStatus() != FolioStatus.OPEN) {
            throw new BusinessRuleException("Folio " + folio.getId() + " is already settled");
        }
    }

    private Folio find(Long folioId) {
        return folioRepository.findById(folioId)
                .orElseThrow(() -> new ResourceNotFoundException("Folio", folioId));
    }

    private Folio findByReservation(Long reservationId) {
        return folioRepository.findByReservationId(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Folio for reservation", reservationId));
    }
}
