package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.CreateRoomRequest;
import com.gulfshore.pms.dto.response.RoomResponse;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.entity.RoomType;
import com.gulfshore.pms.enums.RoomStatus;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.mapper.RoomMapper;
import com.gulfshore.pms.mapper.RoomTypeMapper;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.repository.RoomTypeRepository;
import com.gulfshore.pms.service.impl.RoomServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoomServiceImplTest {

    @Mock RoomRepository roomRepository;
    @Mock RoomTypeRepository roomTypeRepository;
    @Spy RoomMapper roomMapper = Mappers.getMapper(RoomMapper.class);
    @Spy RoomTypeMapper roomTypeMapper = Mappers.getMapper(RoomTypeMapper.class);
    @InjectMocks RoomServiceImpl roomService;

    @Test
    void create_whenNumberIsNew_savesVacantCleanRoom() {
        RoomType gulfView = new RoomType();
        gulfView.setId(1L);
        gulfView.setCode("GVK");
        gulfView.setName("Gulf View King");
        when(roomRepository.existsByNumber("916")).thenReturn(false);
        when(roomTypeRepository.findById(1L)).thenReturn(Optional.of(gulfView));
        when(roomRepository.save(any(Room.class))).thenAnswer(inv -> inv.getArgument(0));

        RoomResponse response = roomService.create(new CreateRoomRequest("916", 9, "GULF", 1L));

        assertThat(response.status()).isEqualTo(RoomStatus.VACANT_CLEAN);
        assertThat(response.roomTypeCode()).isEqualTo("GVK");
    }

    @Test
    void create_whenNumberExists_throwsBusinessRuleException() {
        when(roomRepository.existsByNumber("916")).thenReturn(true);

        assertThatThrownBy(() -> roomService.create(new CreateRoomRequest("916", 9, "GULF", 1L)))
                .isInstanceOf(BusinessRuleException.class);
        verify(roomRepository, never()).save(any());
    }

    @Test
    void create_whenRoomTypeMissing_throwsNotFound() {
        when(roomRepository.existsByNumber("916")).thenReturn(false);
        when(roomTypeRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roomService.create(new CreateRoomRequest("916", 9, "GULF", 9L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateStatus_changesStatus() {
        Room room = new Room();
        room.setNumber("101");
        room.setStatus(RoomStatus.VACANT_CLEAN);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

        RoomResponse response = roomService.updateStatus(1L, RoomStatus.OUT_OF_ORDER);

        assertThat(response.status()).isEqualTo(RoomStatus.OUT_OF_ORDER);
    }

    @Test
    void getAll_withStatus_usesStatusQuery() {
        when(roomRepository.findByStatus(eq(RoomStatus.OCCUPIED), any(Pageable.class)))
                .thenReturn(Page.empty());

        roomService.getAll(RoomStatus.OCCUPIED, PageRequest.of(0, 10));

        verify(roomRepository).findByStatus(eq(RoomStatus.OCCUPIED), any(Pageable.class));
    }

    @Test
    void getById_whenMissing_throwsNotFound() {
        when(roomRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roomService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}