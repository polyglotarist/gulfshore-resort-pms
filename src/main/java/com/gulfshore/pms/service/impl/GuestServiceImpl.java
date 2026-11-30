package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.request.GuestRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.mapper.GuestMapper;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.service.GuestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuestServiceImpl implements GuestService {

    private final GuestRepository guestRepository;
    private final GuestMapper guestMapper;

    @Override
    @Transactional
    public GuestResponse create(GuestRequest request) {
        if (guestRepository.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessRuleException("A guest with this email already exists");
        }
        Guest saved = guestRepository.save(guestMapper.toEntity(request));
        log.info("Guest {} created", saved.getId());
        return guestMapper.toResponse(saved);
    }

    @Override
    public GuestResponse getById(Long id) {
        return guestMapper.toResponse(findGuest(id));
    }

    @Override
    public Page<GuestResponse> search(String query, Pageable pageable) {
        Page<Guest> guests = (query == null || query.isBlank())
            ? guestRepository.findAll(pageable)
            : guestRepository.search(query.trim(), pageable);
        return guests.map(guestMapper::toResponse);
    }

    @Override
    @Transactional
    public GuestResponse update(Long id, GuestRequest request) {
        Guest guest = findGuest(id);
        if (guest.isAnonymised()) {
            throw new BusinessRuleException("Anonymised guests cannot be edited");
        }
        if (!guest.getEmail().equalsIgnoreCase(request.email())
                && guestRepository.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessRuleException("A guest with this email already exists");
        }
        guestMapper.update(guest, request);
        log.info("Guest {} updated", id);
        return guestMapper.toResponse(guest);
    }

    @Override
    @Transactional
    public void anonymise(Long id) {
        Guest guest = findGuest(id);
        guest.setFirstName("Anonymised");
        guest.setLastName("Guest");
        guest.setEmail("anonymised-" + id + "@deleted.invalid");
        guest.setPhone(null);
        guest.setDateOfBirth(null);
        guest.setAllergies(null);
        guest.setSpecialRequests(null);
        guest.setPreferredPillow(null);
        guest.setAnonymised(true);
        log.info("Guest {} anonymised", id);
    }

    private Guest findGuest(Long id) {
        return guestRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Guest", id));
    }
}
