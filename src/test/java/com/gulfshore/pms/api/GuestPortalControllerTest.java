package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.GuestPortalController;
import com.gulfshore.pms.exception.PaymentDeclinedException;
import com.gulfshore.pms.service.GuestPortalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GuestPortalController.class)
@Import({SecurityConfig.class, JwtConfig.class})
class GuestPortalControllerTest {

    private static final String BOOKING = """
        {"roomTypeId":1,"checkIn":"%s","checkOut":"%s","adults":2,"children":0,"ratePlan":"BEST_AVAILABLE","cardToken":"tok_decline"}
        """.formatted(LocalDate.now().plusDays(10), LocalDate.now().plusDays(12));

    @Autowired MockMvc mockMvc;
    @MockitoBean GuestPortalService portalService;

    @Test
    @WithMockUser(username = "amelia.hart@example.com", roles = "GUEST")
    void aGuest_seesTheirOwnBookings() throws Exception {
        when(portalService.myReservations("amelia.hart@example.com")).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/me/reservations")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "amelia.hart@example.com", roles = "GUEST")
    void aDeclinedCard_is402() throws Exception {
        when(portalService.book(eq("amelia.hart@example.com"), any())).thenThrow(new PaymentDeclinedException("Card declined by issuer"));

        mockMvc.perform(post("/api/v1/me/reservations").contentType(MediaType.APPLICATION_JSON).content(BOOKING))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.detail").value("Card declined by issuer"));
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void aBookingWithoutACard_is400() throws Exception {
        mockMvc.perform(post("/api/v1/me/reservations").contentType(MediaType.APPLICATION_JSON).content("{\"roomTypeId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.cardToken").exists());
    }

    @Test
    @WithMockUser(roles = "RECEPTIONIST")
    void staff_useTheStaffEndpoints_not_these() throws Exception {
        mockMvc.perform(get("/api/v1/me/reservations")).andExpect(status().isForbidden());
        verifyNoInteractions(portalService);
    }

    @Test
    void signedOut_is401() throws Exception {
        mockMvc.perform(get("/api/v1/me/profile")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "amelia.hart@example.com", roles = "GUEST")
    void aGuest_ordersRoomService() throws Exception {
        mockMvc.perform(post("/api/v1/me/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[{\"menuItemId\":5,\"quantity\":2}],\"notes\":\"No onions\"}"))
                .andExpect(status().isCreated());
        org.mockito.Mockito.verify(portalService).order(eq("amelia.hart@example.com"), any());
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void anEmptyOrder_is400() throws Exception {
        mockMvc.perform(post("/api/v1/me/orders").contentType(MediaType.APPLICATION_JSON).content("{\"lines\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.lines").exists());
    }

    @Test
    @WithMockUser(username = "amelia.hart@example.com", roles = "GUEST")
    void notCheckedIn_isExplained() throws Exception {
        when(portalService.currentStay("amelia.hart@example.com"))
                .thenThrow(new com.gulfshore.pms.exception.ResourceNotFoundException("You're not checked in, so room service isn't open to you yet"));

        mockMvc.perform(get("/api/v1/me/stay"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("You're not checked in, so room service isn't open to you yet"));
    }
}
