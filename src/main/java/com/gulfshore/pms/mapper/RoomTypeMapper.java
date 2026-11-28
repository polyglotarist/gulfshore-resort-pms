package com.gulfshore.pms.mapper;

import com.gulfshore.pms.dto.response.RoomTypeResponse;
import com.gulfshore.pms.entity.RoomType;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface RoomTypeMapper {
    RoomTypeResponse toResponse(RoomType roomType);
}