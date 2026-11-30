package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.GuestRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.mapper.GuestMapper;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.service.impl.GuestServiceImpl;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GuestServiceImplTest {

    @Mock GuestRepository guestRepository;
    @Spy GuestMapper guestMapper = Mappers.getMapper(GuestMapper.class);
    @InjectMocks GuestServiceImpl guestService;

    private GuestRequest request(String email) {
        return new GuestRequest("Amelia", "Hart", email, null, "US", null, true, null, null, null);
    }

    @Test
    void create_withNewEmail_saves() {
        when(guestRepository.existsByEmailIgnoreCase("a@x.com")).thenReturn(false);
        when(guestRepository.save(any(Guest.class))).thenAnswer(inv -> inv.getArgument(0));

        GuestResponse response = guestService.create(request("a@x.com"));

        assertThat(response.lastName()).isEqualTo("Hart");
        assertThat(response.vip()).isTrue();
    }

    @Test
    void create_withExistingEmail_throws() {
        when(guestRepository.existsByEmailIgnoreCase("a@x.com")).thenReturn(true);

        assertThatThrownBy(() -> guestService.create(request("a@x.com")))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void update_whenAnonymised_throws() {
        Guest guest = new Guest();
        guest.setAnonymised(true);
        when(guestRepository.findById(1L)).thenReturn(Optional.of(guest));

        assertThatThrownBy(() -> guestService.update(1L, request("a@x.com")))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void update_withNewUnusedEmail_updates() {
        Guest guest = new Guest();
        guest.setEmail("old@x.com");
        when(guestRepository.findById(1L)).thenReturn(Optional.of(guest));
        when(guestRepository.existsByEmailIgnoreCase("new@x.com")).thenReturn(false);

        GuestResponse response = guestService.update(1L, request("new@x.com"));

        assertThat(response.email()).isEqualTo("new@x.com");
    }

    @Test
    void update_withEmailOfAnotherGuest_throws() {
        Guest guest = new Guest();
        guest.setEmail("old@x.com");
        when(guestRepository.findById(1L)).thenReturn(Optional.of(guest));
        when(guestRepository.existsByEmailIgnoreCase("taken@x.com")).thenReturn(true);

        assertThatThrownBy(() -> guestService.update(1L, request("taken@x.com")))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void anonymise_removesPersonalData() {
        Guest guest = new Guest();
        guest.setFirstName("Amelia");
        guest.setEmail("a@x.com");
        guest.setPhone("123");
        when(guestRepository.findById(7L)).thenReturn(Optional.of(guest));

        guestService.anonymise(7L);

        assertThat(guest.getEmail()).isEqualTo("anonymised-7@deleted.invalid");
        assertThat(guest.getPhone()).isNull();
        assertThat(guest.isAnonymised()).isTrue();
    }

    @Test
    void search_withBlankQuery_returnsAll() {
        when(guestRepository.findAll(any(Pageable.class))).thenReturn(Page.empty());

        guestService.search(" ", PageRequest.of(0, 10));

        verify(guestRepository).findAll(any(Pageable.class));
    }

    @Test
    void search_withQuery_trimsAndSearches() {
        when(guestRepository.search(any(), any(Pageable.class))).thenReturn(Page.empty());

        guestService.search("  har ", PageRequest.of(0, 10));

        verify(guestRepository).search(org.mockito.ArgumentMatchers.eq("har"), any(Pageable.class));
    }
}
