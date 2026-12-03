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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A whole stay through the real API and database: book, check in, pay, check out, and room moves. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FrontDeskIT {

    private static final int GULF_VIEW_KING = 1;
    private static final int BEACHFRONT_DOUBLE = 2;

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
    void wholeStay_checkInPayCheckOut() throws Exception {
        LocalDate today = LocalDate.now();
        String reservation = book(BEACHFRONT_DOUBLE, today, 2, 2);
        int reservationId = JsonPath.read(reservation, "$.id");
        int roomId = JsonPath.read(reservation, "$.roomId");

        send(post("/api/v1/front-desk/check-in/" + reservationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservation.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.keyCardCode").value(startsWith("KEY-")));
        send(get("/api/v1/rooms/" + roomId)).andExpect(jsonPath("$.status").value("OCCUPIED"));

        send(post("/api/v1/front-desk/check-out/" + reservationId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(startsWith("Folio has an unpaid balance")));

        String folio = send(get("/api/v1/folios/by-reservation/" + reservationId))
                .andExpect(jsonPath("$.charges[0].outlet").value("ROOM"))
                .andReturn().getResponse().getContentAsString();
        int folioId = JsonPath.read(folio, "$.id");
        Number balance = JsonPath.read(folio, "$.balance");
        send(post("/api/v1/folios/" + folioId + "/payments"), """
                {"method":"CARD","amount":%s,"cardToken":"tok_visa"}
                """.formatted(balance))
                .andExpect(status().isOk());

        send(post("/api/v1/front-desk/check-out/" + reservationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_OUT"));
        send(get("/api/v1/rooms/" + roomId)).andExpect(jsonPath("$.status").value("VACANT_DIRTY"));
        send(get("/api/v1/folios/" + folioId)).andExpect(jsonPath("$.status").value("SETTLED"));
    }

    @Test
    void changeRoom_respectsOccupancyAndMovesToAFreeRoom() throws Exception {
        LocalDate in = LocalDate.now().plusDays(5);
        String reservation = book(BEACHFRONT_DOUBLE, in, 3, 1);
        int reservationId = JsonPath.read(reservation, "$.id");
        int currentRoom = JsonPath.read(reservation, "$.roomId");

        int king = freeRooms(GULF_VIEW_KING, in).getFirst();
        send(patch("/api/v1/front-desk/reservations/" + reservationId + "/room"), "{\"roomId\":" + king + "}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("sleeps at most 2")));

        int otherDouble = freeRooms(BEACHFRONT_DOUBLE, in).stream().filter(id -> id != currentRoom).findFirst().orElseThrow();
        send(patch("/api/v1/front-desk/reservations/" + reservationId + "/room"), "{\"roomId\":" + otherDouble + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomId").value(otherDouble));
    }

    @Test
    void checkIn_beforeArrival_returns409() throws Exception {
        String reservation = book(GULF_VIEW_KING, LocalDate.now().plusDays(3), 1, 0);

        send(post("/api/v1/front-desk/check-in/" + JsonPath.read(reservation, "$.id")))
                .andExpect(status().isConflict());
    }

    @Test
    void board_followsAStay_fromArrivalToInHouseToDeparture() throws Exception {
        LocalDate today = LocalDate.now();
        String reservation = book(GULF_VIEW_KING, today, 2, 0);
        int id = JsonPath.read(reservation, "$.id");
        String arrival = "$.arrivals[?(@.reservation.id == " + id + ")]";
        String inHouse = "$.inHouse[?(@.reservation.id == " + id + ")]";
        String departure = "$.departures[?(@.reservation.id == " + id + ")]";

        send(get("/api/v1/front-desk/board"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value(today.toString()))
                .andExpect(jsonPath(arrival + ".roomStatus").value(contains("VACANT_CLEAN")))
                .andExpect(jsonPath(inHouse).isEmpty());

        send(post("/api/v1/front-desk/check-in/" + id)).andExpect(status().isOk());

        send(get("/api/v1/front-desk/board"))
                .andExpect(jsonPath(arrival).isEmpty())
                .andExpect(jsonPath(inHouse + ".roomStatus").value(contains("OCCUPIED")))
                .andExpect(jsonPath(departure).isEmpty());
        // the stay is 2 nights: on check-out day it is a departure, no longer in house
        send(get("/api/v1/front-desk/board?date=" + today.plusDays(2)))
                .andExpect(jsonPath(departure + ".reservation.status").value(contains("CHECKED_IN")))
                .andExpect(jsonPath(inHouse).isEmpty());
    }

    private List<Integer> freeRooms(int roomTypeId, LocalDate in) throws Exception {
        String rooms = send(get("/api/v1/reservations/availability?roomTypeId=" + roomTypeId
                + "&checkIn=" + in + "&checkOut=" + in.plusDays(2)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(rooms, "$[*].id");
    }

    private String book(int roomTypeId, LocalDate in, int adults, int children) throws Exception {
        String guest = send(post("/api/v1/guests"), """
                {"firstName":"Front","lastName":"Desk","email":"frontdesk-%d@example.com"}
                """.formatted(System.nanoTime()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return send(post("/api/v1/reservations"), """
                {"guestId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","adults":%d,"children":%d,"ratePlan":"BEST_AVAILABLE"}
                """.formatted((int) JsonPath.read(guest, "$.id"), roomTypeId, in, in.plusDays(2), adults, children))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", auth));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return send(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
