package com.gulfshore.pms.mapper;

import com.gulfshore.pms.dto.response.ChargeResponse;
import com.gulfshore.pms.dto.response.FolioResponse;
import com.gulfshore.pms.dto.response.PaymentResponse;
import com.gulfshore.pms.entity.Charge;
import com.gulfshore.pms.entity.Folio;
import com.gulfshore.pms.entity.Payment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FolioMapper {

    @Mapping(target = "reservationId", source = "reservation.id")
    @Mapping(target = "confirmationCode", source = "reservation.confirmationCode")
    @Mapping(target = "totalCharges", expression = "java(folio.totalCharges())")
    @Mapping(target = "totalPaid", expression = "java(folio.totalPaid())")
    @Mapping(target = "balance", expression = "java(folio.balance())")
    FolioResponse toResponse(Folio folio);

    ChargeResponse toResponse(Charge charge);

    PaymentResponse toResponse(Payment payment);
}
