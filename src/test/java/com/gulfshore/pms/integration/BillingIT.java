package com.gulfshore.pms.integration;

import com.gulfshore.pms.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Booking → folio → charge → declined and approved payments, through the real API and database. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BillingIT {

    @Autowired MockMvc mockMvc;
    private String auth;

    @BeforeEach
    void login() throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"email":"receptionist@gulfshore.test","password":"Admin123!"}
                            """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        auth = "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    @Test
    void booking_opensAFolio_thatTakesChargesAndPayments() throws Exception {
        int reservationId = book(30, "BEST_AVAILABLE");

        int folioId = JsonPath.read(send(get("/api/v1/folios/by-reservation/" + reservationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.balance").value(0))
                .andReturn().getResponse().getContentAsString(), "$.id");

        send(post("/api/v1/folios/" + folioId + "/charges"), """
                {"outlet":"MINIBAR","description":"Key lime pie and two mojitos","amount":48.00}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.charges[0].id", notNullValue()))
                .andExpect(jsonPath("$.charges[0].taxAmount").value(5.52))
                .andExpect(jsonPath("$.balance").value(53.52));

        send(post("/api/v1/folios/" + folioId + "/payments"), """
                {"method":"CARD","amount":53.52,"cardToken":"tok_decline"}
                """)
                .andExpect(status().isPaymentRequired());

        send(post("/api/v1/folios/" + folioId + "/payments"), """
                {"method":"CARD","amount":53.52,"cardToken":"tok_visa"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments[0].id", notNullValue()))
                .andExpect(jsonPath("$.payments[0].transactionRef").value(org.hamcrest.Matchers.startsWith("MOCK-")))
                .andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    void lateCancellation_postsAnUntaxedPenalty() throws Exception {
        int reservationId = book(1, "BEST_AVAILABLE");

        send(patch("/api/v1/reservations/" + reservationId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancellationFee").value(389.00));

        send(get("/api/v1/folios/by-reservation/" + reservationId))
                .andExpect(jsonPath("$.charges[0].outlet").value("PENALTY"))
                .andExpect(jsonPath("$.charges[0].taxAmount").value(0))
                .andExpect(jsonPath("$.balance").value(389.00));
    }

    private int book(int daysAhead, String ratePlan) throws Exception {
        String guest = send(post("/api/v1/guests"), """
                {"firstName":"Bill","lastName":"Tester","email":"billing-%d@example.com"}
                """.formatted(System.nanoTime()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int guestId = JsonPath.read(guest, "$.id");
        LocalDate in = LocalDate.now().plusDays(daysAhead);
        String reservation = send(post("/api/v1/reservations"), """
                {"guestId":%d,"roomTypeId":1,"checkIn":"%s","checkOut":"%s","adults":2,"children":0,"ratePlan":"%s"}
                """.formatted(guestId, in, in.plusDays(2), ratePlan))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(reservation, "$.id");
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mockMvc.perform(request.header("Authorization", auth));
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String json) throws Exception {
        return send(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
