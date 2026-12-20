package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.DiningController;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.service.ReceiptDeliveryService;
import com.gulfshore.pms.dto.response.InHouseGuestResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DiningController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "FNB_STAFF")
class DiningControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean DiningService diningService;
    @MockitoBean ReceiptDeliveryService receiptDeliveryService;

    @Test
    @WithMockUser(roles = "GUEST")
    void menu_isOpenToAnyLoggedInUser() throws Exception {
        mockMvc.perform(get("/api/v1/dining/menu")).andExpect(status().isOk());
    }

    @Test
    void placeOrder_withNoLines_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/dining/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reservationId\":1,\"lines\":[]}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.lines").exists());
    }

    @Test
    void placeOrder_withQuantityOver20_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/dining/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reservationId\":1,\"lines\":[{\"menuItemId\":5,\"quantity\":21}]}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "RECEPTIONIST")
    void kitchenQueue_asReceptionist_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/dining/orders/open")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "HOUSEKEEPER")
    void updateStatus_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(patch("/api/v1/dining/orders/1/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DELIVERED\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CONCIERGE")
    void bookTable_inThePast_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/dining/tables").contentType(MediaType.APPLICATION_JSON)
                .content("{\"guestName\":\"Hart\",\"partySize\":2,\"reservedAt\":\"2020-01-01T19:00:00\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.reservedAt").exists());
    }

    @Test
    void inHouse_returnsGuestsByRoom() throws Exception {
        when(diningService.getInHouseGuests()).thenReturn(List.of(new InHouseGuestResponse(5L, "412", "Amelia Hart")));

        mockMvc.perform(get("/api/v1/dining/in-house"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roomNumber").value("412"))
                .andExpect(jsonPath("$[0].guestEmail").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "HOUSEKEEPER")
    void inHouse_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/dining/in-house")).andExpect(status().isForbidden());
    }

    @Test
    void deliver_withADeclinedCard_is402() throws Exception {
        org.mockito.Mockito.when(diningService.deliver(org.mockito.ArgumentMatchers.eq(9L), org.mockito.ArgumentMatchers.any()))
                .thenThrow(new com.gulfshore.pms.exception.PaymentDeclinedException("Card declined by issuer"));

        mockMvc.perform(post("/api/v1/dining/orders/9/deliver").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settlement\":\"CARD\",\"cardToken\":\"tok_decline\"}"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.detail").value("Card declined by issuer"));
    }

    @Test
    void deliver_withoutSaying_howItIsPaid_is400() throws Exception {
        mockMvc.perform(post("/api/v1/dining/orders/9/deliver").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.settlement").exists());
    }

    @Test
    @WithMockUser(roles = "RECEPTIONIST")
    void receptionists_printReceipts_butDontDeliver() throws Exception {
        mockMvc.perform(get("/api/v1/dining/orders/9/receipt")).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/dining/orders/9/deliver").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settlement\":\"CASH\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void guests_getReceiptsThroughTheirOwnEndpoint_notThisOne() throws Exception {
        mockMvc.perform(get("/api/v1/dining/orders/9/receipt")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/dining/orders/9/receipt/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"EMAIL\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void outletStaff_sendReceipts_byAKnownChannel() throws Exception {
        mockMvc.perform(post("/api/v1/dining/orders/9/receipt/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"SMS\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/dining/orders/9/receipt/send").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.channel").exists());
    }
}
