package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.CreateRoomRequest;
import com.gulfshore.pms.dto.response.RoomResponse;
import com.gulfshore.pms.dto.response.RoomTypeResponse;
import com.gulfshore.pms.enums.RoomStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface RoomService {
    RoomResponse create(CreateRoomRequest request);
    RoomResponse getById(Long id);
    Page<RoomResponse> getAll(RoomStatus status, Pageable pageable);
    RoomResponse updateStatus(Long id, RoomStatus status);
    List<RoomTypeResponse> getRoomTypes();
}