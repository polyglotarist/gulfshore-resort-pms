package com.gulfshore.pms.service;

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
    void postCharge(Long reservationId, ChargeOutlet outlet, String description, BigDecimal amount);
    BigDecimal balanceOf(Long reservationId);
    void settle(Long reservationId);
}
