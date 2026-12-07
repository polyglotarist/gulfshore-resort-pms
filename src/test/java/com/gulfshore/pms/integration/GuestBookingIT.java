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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The booking site end to end: sign up, find a room and a price, book with a test card, see and cancel it. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GuestBookingIT {

    @Autowired MockMvc mockMvc;

    private final LocalDate checkIn = LocalDate.now().plusDays(60);
    private final LocalDate checkOut = checkIn.plusDays(3);

    @Test
    void signUp_search_book_list_cancel() throws Exception {
        String guest = register("Amelia", "Hart");

        String stays = mockMvc.perform(get("/api/v1/public/stays")
                        .param("checkIn", checkIn.toString()).param("checkOut", checkOut.toString()).param("adults", "3"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // Gulf View King sleeps 2, so a party of 3 doesn't see it
        assertThat(JsonPath.<List<String>>read(stays, "$[*].code")).doesNotContain("GVK").contains("BDQ", "BVS", "PHS");
        String bdqTotal = JsonPath.read(stays, "$[?(@.code == 'BDQ')].rates[?(@.ratePlan == 'BEST_AVAILABLE')].roomTotal").toString();
        assertThat(bdqTotal).isEqualTo("[1287.0]");

        Map<String, Object> booking = Map.of("roomTypeId", 2, "checkIn", checkIn.toString(), "checkOut", checkOut.toString(),
                "adults", 3, "children", 0, "ratePlan", "BEST_AVAILABLE", "cardToken", "tok_decline");
        send(post("/api/v1/me/reservations"), guest, json(booking))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.detail").value("Card declined by issuer"));

        String booked = send(post("/api/v1/me/reservations"), guest, json(with(booking, "cardToken", "tok_visa")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.guestName").value("Amelia Hart"))
                .andExpect(jsonPath("$.totalAmount").value(1287.0))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(booked, "$.id");

        send(get("/api/v1/me/reservations"), guest, null)
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$.length()").value(1));

        String stranger = register("Noah", "Fitzgerald");
        send(patch("/api/v1/me/reservations/" + id + "/cancel"), stranger, null).andExpect(status().isNotFound());
        send(get("/api/v1/me/reservations"), stranger, null).andExpect(jsonPath("$.length()").value(0));

        send(patch("/api/v1/me/reservations/" + id + "/cancel"), guest, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationFee").value(0));
    }

    @Test
    void signingUpTwice_orWithAnEmailTheHotelKnows_isRefused() throws Exception {
        String email = "twice-" + System.nanoTime() + "@example.com";
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "A", "lastName", "B", "email", email, "password", "Sunset2026!"))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "A", "lastName", "B", "email", email.toUpperCase(), "password", "Sunset2026!"))))
                .andExpect(status().isConflict());
        // and the new account signs in with any capitalisation
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email.toUpperCase(), "password", "Sunset2026!"))))
                .andExpect(status().isOk());
    }

    @Test
    void theDevGuestLogin_hasNoGuestProfile_andStaffCantUseThePortal() throws Exception {
        send(get("/api/v1/me/profile"), login("guest@gulfshore.test", "Admin123!"), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No guest profile is linked to this login"));
        send(get("/api/v1/me/reservations"), login("receptionist@gulfshore.test", "Admin123!"), null)
                .andExpect(status().isForbidden());
    }

    private String register(String first, String last) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", first, "lastName", last,
                                "email", first.toLowerCase() + "-" + System.nanoTime() + "@example.com", "password", "Sunset2026!"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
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

    private static Map<String, Object> with(Map<String, Object> map, String key, Object value) {
        var copy = new java.util.HashMap<>(map);
        copy.put(key, value);
        return copy;
    }

    private static String json(Map<String, ?> map) {
        StringBuilder s = new StringBuilder("{");
        map.forEach((k, v) -> s.append(s.length() > 1 ? "," : "").append('"').append(k).append("\":")
                .append(v instanceof Number ? v.toString() : "\"" + v + "\""));
        return s.append('}').toString();
    }
}
