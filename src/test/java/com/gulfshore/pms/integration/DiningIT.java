package com.gulfshore.pms.integration;

import com.gulfshore.pms.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Room service from order to folio, and restaurant tables, through the real API and database. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DiningIT {

    @Autowired MockMvc mockMvc;

    @Test
    void roomService_deliveredOrder_landsOnTheFolioWithTax() throws Exception {
        String receptionist = login("receptionist");
        String kitchen = login("fnb_staff");
        int reservationId = checkedInReservation(receptionist);

        String menu = send(kitchen, get("/api/v1/dining/menu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andReturn().getResponse().getContentAsString();
        List<Integer> pie = JsonPath.read(menu, "$[?(@.name == 'Key Lime Pie')].id");

        String order = send(kitchen, post("/api/v1/dining/orders"), """
                {"reservationId":%d,"lines":[{"menuItemId":%d,"quantity":2}],"notes":"Two forks"}
                """.formatted(reservationId, pie.getFirst()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(28.00))
                .andReturn().getResponse().getContentAsString();
        int orderId = JsonPath.read(order, "$.id");
        send(kitchen, get("/api/v1/dining/orders/open")).andExpect(jsonPath("$[*].id", hasItem(orderId)));

        send(kitchen, patch("/api/v1/dining/orders/" + orderId + "/status"), "{\"status\":\"PREPARING\"}")
                .andExpect(status().isOk());
        send(kitchen, patch("/api/v1/dining/orders/" + orderId + "/status"), "{\"status\":\"DELIVERED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveredAt").exists());
        send(kitchen, patch("/api/v1/dining/orders/" + orderId + "/status"), "{\"status\":\"PREPARING\"}")
                .andExpect(status().isConflict());
        send(kitchen, get("/api/v1/dining/orders/open")).andExpect(jsonPath("$[*].id", not(hasItem(orderId))));

        send(receptionist, get("/api/v1/folios/by-reservation/" + reservationId))
                .andExpect(jsonPath("$.charges[?(@.outlet == 'ROOM_SERVICE')].amount").value(hasItem(28.00)))
                .andExpect(jsonPath("$.charges[?(@.outlet == 'ROOM_SERVICE')].taxAmount").value(hasItem(3.22)));
    }

    @Test
    void tables_fillUpToCapacity_andListByDay() throws Exception {
        String concierge = login("concierge");
        LocalDate day = LocalDate.now().plusDays(12);

        for (int i = 0; i < 3; i++) {
            send(concierge, post("/api/v1/dining/tables"), table("Party " + i, 12, day + "T19:30:00"))
                    .andExpect(status().isCreated());
        }
        send(concierge, post("/api/v1/dining/tables"), table("Large", 6, day + "T19:30:00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Only 4 covers left at 19:30"));
        send(concierge, post("/api/v1/dining/tables"), table("Fits", 4, day + "T19:30:00"))
                .andExpect(status().isCreated());

        send(concierge, get("/api/v1/dining/tables?date=" + day))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));
    }

    @Test
    void tables_aMidnightBooking_isListedOnItsOwnDayOnly() throws Exception {
        String concierge = login("concierge");
        LocalDate day = LocalDate.now().plusDays(20);

        send(concierge, post("/api/v1/dining/tables"), table("Late", 2, day.plusDays(1) + "T00:00:00"))
                .andExpect(status().isCreated());

        send(concierge, get("/api/v1/dining/tables?date=" + day))
                .andExpect(jsonPath("$.length()").value(0));
        send(concierge, get("/api/v1/dining/tables?date=" + day.plusDays(1)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    private String table(String name, int size, String at) {
        return """
            {"guestName":"%s","partySize":%d,"reservedAt":"%s"}
            """.formatted(name, size, at);
    }

    private int checkedInReservation(String auth) throws Exception {
        String guest = send(auth, post("/api/v1/guests"), """
                {"firstName":"Room","lastName":"Service","email":"rs-%d@example.com"}
                """.formatted(System.nanoTime()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        LocalDate today = LocalDate.now();
        String reservation = send(auth, post("/api/v1/reservations"), """
                {"guestId":%d,"roomTypeId":3,"checkIn":"%s","checkOut":"%s","adults":2,"children":0,"ratePlan":"BEST_AVAILABLE"}
                """.formatted((int) JsonPath.read(guest, "$.id"), today, today.plusDays(2)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int reservationId = JsonPath.read(reservation, "$.id");
        send(auth, post("/api/v1/front-desk/check-in/" + reservationId)).andExpect(status().isOk());
        return reservationId;
    }

    private String login(String role) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + role + "@gulfshore.test\",\"password\":\"Admin123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    private ResultActions send(String auth, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", auth));
    }

    private ResultActions send(String auth, MockHttpServletRequestBuilder request, String json) throws Exception {
        return send(auth, request.contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
