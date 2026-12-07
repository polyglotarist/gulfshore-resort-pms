package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.response.PaymentResponse;
import com.gulfshore.pms.dto.response.ChargeResponse;
import com.gulfshore.pms.dto.request.PaymentRequest;
import com.gulfshore.pms.dto.request.PostChargeRequest;
import com.gulfshore.pms.dto.response.FolioResponse;
import com.gulfshore.pms.entity.Reservation;
import com.gulfshore.pms.enums.ChargeOutlet;

import java.math.BigDecimal;

public interface FolioService {
    FolioResponse getById(Long folioId);
    FolioResponse getByReservation(Long reservationId);
    FolioResponse postCharge(Long folioId, PostChargeRequest request);
    FolioResponse pay(Long folioId, PaymentRequest request);

    // used by other modules
    void openFor(Reservation reservation);
    /** Posts a charge (plus tax if the outlet is taxable) and returns it, tax included. */
    ChargeResponse postCharge(Long reservationId, ChargeOutlet outlet, String description, BigDecimal amount);

    /** Takes a payment on the stay's folio (same rules as {@link #pay}); returns the payment, with its reference. */
    PaymentResponse payForReservation(Long reservationId, PaymentRequest request);
    BigDecimal balanceOf(Long reservationId);
    void settle(Long reservationId);
}
