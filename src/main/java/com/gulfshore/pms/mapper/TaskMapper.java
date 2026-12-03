package com.gulfshore.pms.mapper;

import com.gulfshore.pms.dto.response.TaskResponse;
import com.gulfshore.pms.entity.HousekeepingTask;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TaskMapper {

    @Mapping(target = "roomId", source = "room.id")
    @Mapping(target = "roomNumber", source = "room.number")
    @Mapping(target = "assignedToId", source = "assignedTo.id")
    @Mapping(target = "assignedToName", expression = "java(t.getAssignedTo() == null ? null : t.getAssignedTo().getFirstName() + \" \" + t.getAssignedTo().getLastName())")
    TaskResponse toResponse(HousekeepingTask t);
}
