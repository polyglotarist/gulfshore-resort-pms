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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Room service from the guest's phone to the receipt: the guest orders, the kitchen prepares it, it's delivered and
 * paid at the door (a declined card first), and the guest gets a receipt that only they can see.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FoodFlowIT {

    private static final int BAYSIDE_SUITE = 3;

    @Autowired MockMvc mockMvc;

    @Test
    void guestOrders_kitchenPrepares_declinedThenPaidByCard_receipt() throws Exception {
        String guest = register("Priya");
        String desk = login("receptionist@gulfshore.test");
        String kitchen = login("fnb_staff@gulfshore.test");
        String manager = login("manager@gulfshore.test");

        // before checking in, there's no room to send food to
        send(get("/api/v1/me/stay"), guest, null).andExpect(status().isNotFound());

        LocalDate today = LocalDate.now();
        String booked = send(post("/api/v1/me/reservations"), guest, """
                {"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","adults":2,"children":0,"ratePlan":"BEST_AVAILABLE","cardToken":"tok_visa"}
                """.formatted(BAYSIDE_SUITE, today, today.plusDays(2)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int stayId = JsonPath.read(booked, "$.id");
        int roomId = JsonPath.read(booked, "$.roomId");
        // other tests may have left the room waiting for housekeeping
        send(patch("/api/v1/rooms/" + roomId + "/status"), manager, "{\"status\":\"VACANT_CLEAN\"}").andExpect(status().isOk());
        send(post("/api/v1/front-desk/check-in/" + stayId), desk, null).andExpect(status().isOk());

        send(get("/api/v1/me/stay"), guest, null).andExpect(jsonPath("$.id").value(stayId));
        String menu = send(get("/api/v1/dining/menu"), guest, null).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int pie = JsonPath.<List<Integer>>read(menu, "$[?(@.name == 'Key Lime Pie')].id").getFirst();

        String placed = send(post("/api/v1/me/orders"), guest, "{\"lines\":[{\"menuItemId\":%d,\"quantity\":2}],\"notes\":\"Two forks\"}".formatted(pie))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.total").value(28.0))
                .andReturn().getResponse().getContentAsString();
        int orderId = JsonPath.read(placed, "$.id");

        // the kitchen sees it and starts it
        send(get("/api/v1/dining/orders/open"), kitchen, null).andExpect(jsonPath("$[?(@.id == " + orderId + ")].notes").value("Two forks"));
        send(patch("/api/v1/dining/orders/" + orderId + "/status"), kitchen, "{\"status\":\"PREPARING\"}").andExpect(status().isOk());
        send(get("/api/v1/me/orders/" + orderId + "/receipt"), guest, null).andExpect(status().isConflict());

        // a declined card at the door: nothing changes, nothing is charged
        send(post("/api/v1/dining/orders/" + orderId + "/deliver"), kitchen, "{\"settlement\":\"CARD\",\"cardToken\":\"tok_decline\"}")
                .andExpect(status().isPaymentRequired());
        send(get("/api/v1/me/orders"), guest, null).andExpect(jsonPath("$[0].status").value("PREPARING"));
        String folio = send(get("/api/v1/folios/by-reservation/" + stayId), desk, null).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<String>>read(folio, "$.charges[*].outlet")).containsExactly("ROOM");
        assertThat(JsonPath.<List<Object>>read(folio, "$.payments")).isEmpty();

        // another card works: the order is on the bill and so is the payment for it, tax included
        send(post("/api/v1/dining/orders/" + orderId + "/deliver"), kitchen, "{\"settlement\":\"CARD\",\"cardToken\":\"tok_visa\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.settlement").value("CARD"))
                .andExpect(jsonPath("$.tax").value(3.22))
                .andExpect(jsonPath("$.paymentRef").value(startsWith("MOCK-")));
        folio = send(get("/api/v1/folios/by-reservation/" + stayId), desk, null).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<String>>read(folio, "$.charges[*].outlet")).containsExactly("ROOM", "ROOM_SERVICE");
        assertThat(JsonPath.<List<Double>>read(folio, "$.payments[*].amount")).containsExactly(31.22);

        send(get("/api/v1/me/orders/" + orderId + "/receipt"), guest, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptNumber").value(startsWith("RS-")))
                .andExpect(jsonPath("$.guestName").value("Priya Guest"))
                .andExpect(jsonPath("$.lines[0].menuItemName").value("Key Lime Pie"))
                .andExpect(jsonPath("$.subtotal").value(28.0))
                .andExpect(jsonPath("$.tax").value(3.22))
                .andExpect(jsonPath("$.total").value(31.22))
                .andExpect(jsonPath("$.settlement").value("CARD"));
        send(get("/api/v1/dining/orders/" + orderId + "/receipt"), desk, null).andExpect(status().isOk());
        send(get("/api/v1/me/orders/" + orderId + "/receipt"), register("Noah"), null).andExpect(status().isNotFound());

        // the receipt by email to the address on the profile, or by text; this guest gave no mobile number
        send(post("/api/v1/me/orders/" + orderId + "/receipt/send"), guest, "{\"channel\":\"EMAIL\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sentTo").value("p•••@example.com"))
                .andExpect(jsonPath("$.message").value(containsString("2 x Key Lime Pie: $28.00")))
                .andExpect(jsonPath("$.simulated").value(true));
        send(post("/api/v1/dining/orders/" + orderId + "/receipt/send"), kitchen, "{\"channel\":\"SMS\"}")
                .andExpect(status().isConflict());
        send(post("/api/v1/dining/orders/" + orderId + "/receipt/send"), kitchen, "{\"channel\":\"SMS\",\"to\":\"(239) 555-0142\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sentTo").value("••• 0142"));
        int folioId = JsonPath.read(folio, "$.id");
        send(post("/api/v1/folios/" + folioId + "/send"), desk, "{\"channel\":\"EMAIL\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("Room service order #" + orderId + ": $28.00 + $3.22 tax")));
        send(post("/api/v1/me/orders/" + orderId + "/receipt/send"), register("Noah"), "{\"channel\":\"EMAIL\"}")
                .andExpect(status().isNotFound());
    }

    private String register(String first) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"%s\",\"lastName\":\"Guest\",\"email\":\"%s-%d@example.com\",\"password\":\"Sunset2026!\"}"
                                .formatted(first, first.toLowerCase(), System.nanoTime())))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    private String login(String email) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"Admin123!\"}".formatted(email)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String auth, String body) throws Exception {
        request.header("Authorization", auth);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }
}
