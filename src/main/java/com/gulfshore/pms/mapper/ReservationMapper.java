package com.gulfshore.pms.mapper;

import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.entity.Reservation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ReservationMapper {

    @Mapping(target = "guestId", source = "guest.id")
    @Mapping(target = "guestName", expression = "java(r.getGuest().getFirstName() + \" \" + r.getGuest().getLastName())")
    @Mapping(target = "guestEmail", source = "guest.email")
    @Mapping(target = "roomId", source = "room.id")
    @Mapping(target = "roomNumber", source = "room.number")
    @Mapping(target = "roomTypeCode", source = "room.roomType.code")
    ReservationResponse toResponse(Reservation r);
}
