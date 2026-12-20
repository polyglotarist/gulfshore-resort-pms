package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.FolioController;
import com.gulfshore.pms.exception.PaymentDeclinedException;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.ReceiptDeliveryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FolioController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "RECEPTIONIST")
class FolioControllerTest {

    private static final String CHARGE = """
        {"outlet":"RESTAURANT","description":"Grouper sandwich","amount":24.00}
        """;
    private static final String PAYMENT = """
        {"method":"CARD","amount":10.00,"cardToken":"tok_decline"}
        """;

    @Autowired MockMvc mockMvc;
    @MockitoBean FolioService folioService;
    @MockitoBean ReceiptDeliveryService receiptDeliveryService;

    @Test
    void send_isForTheDesk() throws Exception {
        mockMvc.perform(post("/api/v1/folios/1/send").contentType(MediaType.APPLICATION_JSON).content("{\"channel\":\"EMAIL\"}"))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "FNB_STAFF")
    void send_asRestaurantStaff_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/folios/1/send").contentType(MediaType.APPLICATION_JSON).content("{\"channel\":\"EMAIL\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void postCharge_withZeroAmount_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/folios/1/charges").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"outlet":"MINIBAR","description":"Water","amount":0}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.amount").exists());
    }

    @Test
    @WithMockUser(roles = "FNB_STAFF")
    void postCharge_asRestaurantStaff_returns200() throws Exception {
        mockMvc.perform(post("/api/v1/folios/1/charges").contentType(MediaType.APPLICATION_JSON).content(CHARGE))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "HOUSEKEEPER")
    void postCharge_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/folios/1/charges").contentType(MediaType.APPLICATION_JSON).content(CHARGE))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "FNB_STAFF")
    void pay_asRestaurantStaff_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/folios/1/payments").contentType(MediaType.APPLICATION_JSON).content(PAYMENT))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "SPA_STAFF")
    void getById_asSpaStaff_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/folios/1"))
            .andExpect(status().isForbidden());
    }

    @Test
    void pay_whenCardDeclined_returns402() throws Exception {
        when(folioService.pay(eq(1L), any())).thenThrow(new PaymentDeclinedException("Card declined by issuer"));

        mockMvc.perform(post("/api/v1/folios/1/payments").contentType(MediaType.APPLICATION_JSON).content(PAYMENT))
            .andExpect(status().isPaymentRequired())
            .andExpect(jsonPath("$.title").value("Payment declined"));
    }
}
