package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.ReservationController;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.enums.RatePlan;
import com.gulfshore.pms.enums.ReservationStatus;
import com.gulfshore.pms.exception.RoomUnavailableException;
import com.gulfshore.pms.service.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReservationController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "RECEPTIONIST")
class ReservationControllerTest {

    private static final String BOOKING = """
        {"guestId":1,"roomTypeId":1,"checkIn":"%s","checkOut":"%s","adults":2,"children":0,"ratePlan":"BEST_AVAILABLE"}
        """.formatted(LocalDate.now().plusDays(10), LocalDate.now().plusDays(12));

    @Autowired MockMvc mockMvc;
    @MockitoBean ReservationService reservationService;

    @Test
    void create_withMissingFields_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/reservations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"guestId\":1}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.roomTypeId").exists())
            .andExpect(jsonPath("$.fieldErrors.ratePlan").exists());
    }

    @Test
    void create_whenSoldOut_returns409() throws Exception {
        when(reservationService.create(any())).thenThrow(new RoomUnavailableException("No Penthouse Suite is available"));

        mockMvc.perform(post("/api/v1/reservations").contentType(MediaType.APPLICATION_JSON).content(BOOKING))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value("No Penthouse Suite is available"));
    }

    @Test
    void create_returns201WithLocation() throws Exception {
        when(reservationService.create(any())).thenReturn(reservation("amelia@example.com"));

        mockMvc.perform(post("/api/v1/reservations").contentType(MediaType.APPLICATION_JSON).content(BOOKING))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.confirmationCode").value("GSABCD2345"));
    }

    @Test
    @WithMockUser(roles = "HOUSEKEEPER")
    void create_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/reservations").contentType(MediaType.APPLICATION_JSON).content(BOOKING))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "amelia@example.com", roles = "GUEST")
    void getById_asTheBookingGuest_returns200() throws Exception {
        when(reservationService.getById(7L)).thenReturn(reservation("amelia@example.com"));

        mockMvc.perform(get("/api/v1/reservations/7"))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "someone-else@example.com", roles = "GUEST")
    void getById_asAnotherGuest_returns403() throws Exception {
        when(reservationService.getById(7L)).thenReturn(reservation("amelia@example.com"));

        mockMvc.perform(get("/api/v1/reservations/7"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CONCIERGE")
    void cancel_asConcierge_returns403() throws Exception {
        mockMvc.perform(patch("/api/v1/reservations/7/cancel"))
            .andExpect(status().isForbidden());
    }

    private ReservationResponse reservation(String guestEmail) {
        return new ReservationResponse(7L, "GSABCD2345", 1L, "Amelia Hart", guestEmail, 101L, "101", "GVK",
                LocalDate.now().plusDays(10), LocalDate.now().plusDays(12), 2, 0, ReservationStatus.CONFIRMED,
                RatePlan.BEST_AVAILABLE, new BigDecimal("389.00"), new BigDecimal("778.00"), null);
    }
}
