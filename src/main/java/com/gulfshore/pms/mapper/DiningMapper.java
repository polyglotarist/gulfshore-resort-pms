package com.gulfshore.pms.mapper;

import com.gulfshore.pms.dto.response.MenuItemResponse;
import com.gulfshore.pms.dto.response.OrderLineResponse;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.dto.response.TableReservationResponse;
import com.gulfshore.pms.entity.MenuItem;
import com.gulfshore.pms.entity.OrderLine;
import com.gulfshore.pms.entity.RoomServiceOrder;
import com.gulfshore.pms.entity.TableReservation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface DiningMapper {

    MenuItemResponse toResponse(MenuItem item);

    @Mapping(target = "reservationId", source = "reservation.id")
    @Mapping(target = "roomNumber", source = "reservation.room.number")
    OrderResponse toResponse(RoomServiceOrder order);

    @Mapping(target = "menuItemName", source = "menuItem.name")
    @Mapping(target = "lineTotal", expression = "java(line.lineTotal())")
    OrderLineResponse toResponse(OrderLine line);

    TableReservationResponse toResponse(TableReservation table);
}
