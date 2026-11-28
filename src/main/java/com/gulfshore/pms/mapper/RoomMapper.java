package com.gulfshore.pms.mapper;

import com.gulfshore.pms.dto.response.RoomResponse;
import com.gulfshore.pms.entity.Room;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface RoomMapper {

    @Mapping(target = "roomTypeCode", source = "roomType.code")
    @Mapping(target = "roomTypeName", source = "roomType.name")
    RoomResponse toResponse(Room room);
}