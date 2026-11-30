package com.gulfshore.pms.controller;

import com.gulfshore.pms.dto.request.GuestRequest;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.service.GuestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/guests")
@RequiredArgsConstructor
@Tag(name = "Guests", description = "Guest profiles and preferences")
@PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','CONCIERGE')")
public class GuestController {

    private final GuestService guestService;

    @PostMapping
    @Operation(summary = "Create a guest profile")
    public ResponseEntity<GuestResponse> create(@Valid @RequestBody GuestRequest request) {
        GuestResponse created = guestService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/guests/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a guest (also serves as the GDPR data export)")
    public GuestResponse getById(@PathVariable Long id) {
        return guestService.getById(id);
    }

    @GetMapping
    @Operation(summary = "Search guests by name or email")
    public Page<GuestResponse> search(@RequestParam(required = false) String query,
                                      @ParameterObject Pageable pageable) {
        return guestService.search(query, pageable);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a guest profile")
    public GuestResponse update(@PathVariable Long id, @Valid @RequestBody GuestRequest request) {
        return guestService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Anonymise a guest (right to be forgotten)")
    public ResponseEntity<Void> anonymise(@PathVariable Long id) {
        guestService.anonymise(id);
        return ResponseEntity.noContent().build();
    }
}
