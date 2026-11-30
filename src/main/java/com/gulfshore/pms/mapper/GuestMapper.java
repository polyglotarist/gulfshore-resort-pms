package com.gulfshore.pms.mapper;

import com.gulfshore.pms.dto.request.GuestRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.entity.Guest;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface GuestMapper {

    GuestResponse toResponse(Guest guest);

    Guest toEntity(GuestRequest request);

    void update(@MappingTarget Guest guest, GuestRequest request);
}
