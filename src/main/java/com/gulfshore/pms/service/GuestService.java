package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.GuestRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface GuestService {
    GuestResponse create(GuestRequest request);
    GuestResponse getById(Long id);
    Page<GuestResponse> search(String query, Pageable pageable);
    GuestResponse update(Long id, GuestRequest request);
    void anonymise(Long id);
}
