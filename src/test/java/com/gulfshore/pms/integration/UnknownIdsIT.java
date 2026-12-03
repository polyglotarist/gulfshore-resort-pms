package com.gulfshore.pms.integration;

import com.gulfshore.pms.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every lookup by an id that doesn't exist answers 404 with a clear message, never 500. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UnknownIdsIT {

    private static final String SOON = LocalDate.now().plusDays(3).toString();
    private static final String LATER = LocalDate.now().plusDays(4).toString();

    @Autowired MockMvc mockMvc;
    private String admin;

    @BeforeEach
    void login() throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@gulfshore.test\",\"password\":\"Admin123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        admin = "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    @ParameterizedTest(name = "{0} {1} -> {3}")
    @CsvSource(delimiter = '|', textBlock = """
        GET   | /api/v1/guests/999999                           |                                                                  | Guest 999999 not found
        GET   | /api/v1/reservations/999999                     |                                                                  | Reservation 999999 not found
        PATCH | /api/v1/reservations/999999/cancel              |                                                                  | Reservation 999999 not found
        POST  | /api/v1/reservations                            | {"guestId":999999,"roomTypeId":1,"checkIn":"SOON","checkOut":"LATER","adults":1,"children":0,"ratePlan":"BEST_AVAILABLE"} | Guest 999999 not found
        GET   | /api/v1/folios/999999                           |                                                                  | Folio 999999 not found
        GET   | /api/v1/folios/by-reservation/999999            |                                                                  | Folio for reservation 999999 not found
        POST  | /api/v1/front-desk/check-in/999999              |                                                                  | Reservation 999999 not found
        PATCH | /api/v1/housekeeping/tasks/999999/start         |                                                                  | Housekeeping task 999999 not found
        POST  | /api/v1/housekeeping/maintenance                | {"roomId":999999,"notes":"Leak"}                                 | Room 999999 not found
        PATCH | /api/v1/dining/orders/999999/status             | {"status":"PREPARING"}                                           | Order 999999 not found
        POST  | /api/v1/dining/orders                           | {"reservationId":999999,"lines":[{"menuItemId":1,"quantity":1}]} | Reservation 999999 not found
        PATCH | /api/v1/staff/employees/999999/deactivate       |                                                                  | Employee 999999 not found
        POST  | /api/v1/staff/employees                         | {"firstName":"A","lastName":"B","department":"SPA","position":"Therapist","appUserId":999999} | User 999999 not found
        """)
    void unknownId_returns404(String method, String path, String body, String message) throws Exception {
        var request = request(HttpMethod.valueOf(method), path).header("Authorization", admin);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body.replace("SOON", SOON).replace("LATER", LATER));
        }
        mockMvc.perform(request)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(endsWith(message)));
    }
}
