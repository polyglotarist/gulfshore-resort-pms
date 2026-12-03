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

/** Check-out → departure clean → assign → start → complete → inspect → room sellable, through the real API. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HousekeepingIT {

    private static final int GULF_VIEW_KING = 1;
    private static final int PENTHOUSE_SUITE = 4;

    @Autowired MockMvc mockMvc;

    @Test
    void checkOut_createsADepartureClean_thatEndsWithASellableRoom() throws Exception {
        String receptionist = login("receptionist");
        String manager = login("manager");
        String housekeeper = login("housekeeper");

        int roomId = checkedOutRoom(receptionist);
        int taskId = taskFor(manager, roomId, "DEPARTURE_CLEAN");

        send(manager, patch("/api/v1/housekeeping/tasks/" + taskId + "/inspect"))
                .andExpect(status().isConflict());

        send(manager, patch("/api/v1/housekeeping/tasks/" + taskId + "/assign"),
                "{\"employeeId\":" + housekeeperEmployeeId(manager) + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedToName").value("Housekeeper Tester"));
        send(housekeeper, get("/api/v1/housekeeping/tasks/mine"))
                .andExpect(jsonPath("$[*].id", hasItem(taskId)));
        send(housekeeper, patch("/api/v1/housekeeping/tasks/" + taskId + "/start")).andExpect(status().isOk());
        send(housekeeper, patch("/api/v1/housekeeping/tasks/" + taskId + "/complete")).andExpect(status().isOk());
        send(housekeeper, get("/api/v1/housekeeping/tasks/mine"))
                .andExpect(jsonPath("$[*].id", not(hasItem(taskId))));

        send(manager, patch("/api/v1/housekeeping/tasks/" + taskId + "/inspect"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INSPECTED"));
        send(manager, get("/api/v1/rooms/" + roomId)).andExpect(jsonPath("$.status").value("VACANT_CLEAN"));
    }

    @Test
    void maintenance_takesTheRoomOffSale_untilTheRepairIsInspected() throws Exception {
        String manager = login("manager");
        LocalDate in = LocalDate.now().plusDays(1);
        String free = send(manager, get("/api/v1/reservations/availability?roomTypeId=" + PENTHOUSE_SUITE
                + "&checkIn=" + in + "&checkOut=" + in.plusDays(1)))
                .andReturn().getResponse().getContentAsString();
        int roomId = ((List<Integer>) JsonPath.read(free, "$[*].id")).getFirst();

        String task = send(manager, post("/api/v1/housekeeping/maintenance"),
                "{\"roomId\":" + roomId + ",\"notes\":\"Balcony slider stuck, sand in the track\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andReturn().getResponse().getContentAsString();
        int taskId = JsonPath.read(task, "$.id");
        send(manager, get("/api/v1/rooms/" + roomId)).andExpect(jsonPath("$.status").value("OUT_OF_ORDER"));
        send(manager, get("/api/v1/reservations/availability?roomTypeId=" + PENTHOUSE_SUITE
                + "&checkIn=" + in + "&checkOut=" + in.plusDays(1)))
                .andExpect(jsonPath("$[*].id", not(hasItem(roomId))));

        for (String step : List.of("start", "complete", "inspect")) {
            send(manager, patch("/api/v1/housekeeping/tasks/" + taskId + "/" + step)).andExpect(status().isOk());
        }
        send(manager, get("/api/v1/rooms/" + roomId)).andExpect(jsonPath("$.status").value("VACANT_CLEAN"));
    }

    /** Books a Gulf View King for tonight, checks in, pays and checks out; returns the room id. */
    private int checkedOutRoom(String auth) throws Exception {
        String guest = send(auth, post("/api/v1/guests"), """
                {"firstName":"House","lastName":"Keeping","email":"hk-%d@example.com"}
                """.formatted(System.nanoTime()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        LocalDate today = LocalDate.now();
        String reservation = send(auth, post("/api/v1/reservations"), """
                {"guestId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","adults":1,"children":0,"ratePlan":"BEST_AVAILABLE"}
                """.formatted((int) JsonPath.read(guest, "$.id"), GULF_VIEW_KING, today, today.plusDays(1)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int reservationId = JsonPath.read(reservation, "$.id");
        send(auth, post("/api/v1/front-desk/check-in/" + reservationId)).andExpect(status().isOk());
        String folio = send(auth, get("/api/v1/folios/by-reservation/" + reservationId))
                .andReturn().getResponse().getContentAsString();
        send(auth, post("/api/v1/folios/" + JsonPath.read(folio, "$.id") + "/payments"),
                "{\"method\":\"CASH\",\"amount\":" + JsonPath.read(folio, "$.balance") + "}")
                .andExpect(status().isOk());
        send(auth, post("/api/v1/front-desk/check-out/" + reservationId)).andExpect(status().isOk());
        return JsonPath.read(reservation, "$.roomId");
    }

    private int taskFor(String auth, int roomId, String type) throws Exception {
        String tasks = send(auth, get("/api/v1/housekeeping/tasks?size=200"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(tasks,
                "$.content[?(@.roomId == " + roomId + " && @.type == '" + type + "' && @.status == 'PENDING')].id");
        return ids.getFirst();
    }

    private int housekeeperEmployeeId(String auth) throws Exception {
        String staff = send(auth, get("/api/v1/staff/employees?department=HOUSEKEEPING&size=100"))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(staff, "$.content[?(@.email == 'housekeeper@gulfshore.test')].id");
        return ids.getFirst();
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
