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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Employees and the shift roster through the real API and database, including "my shifts" from the token. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StaffIT {

    @Autowired MockMvc mockMvc;

    @Test
    void manager_rostersAnEmployee_andOverlapsAreRefused() throws Exception {
        String manager = login("manager");
        LocalDate day = LocalDate.now().plusDays(7);

        String employee = send(manager, post("/api/v1/staff/employees"), """
                {"firstName":"Marisol","lastName":"Reyes","department":"HOUSEKEEPING","position":"Room Attendant"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        int employeeId = JsonPath.read(employee, "$.id");

        send(manager, post("/api/v1/staff/shifts"), shift(employeeId, day, "07:00", "15:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeName").value("Marisol Reyes"));
        send(manager, post("/api/v1/staff/shifts"), shift(employeeId, day, "14:00", "18:00"))
                .andExpect(status().isConflict());

        send(manager, get("/api/v1/staff/shifts?from=" + day + "&to=" + day))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeId", hasItem(employeeId)));
    }

    @Test
    void seededHousekeeper_seesOnlyTheirOwnShifts() throws Exception {
        String manager = login("manager");
        LocalDate day = LocalDate.now().plusDays(8);
        String housekeeping = send(manager, get("/api/v1/staff/employees?department=HOUSEKEEPING&size=100"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(housekeeping, "$.content[?(@.email == 'housekeeper@gulfshore.test')].id");
        send(manager, post("/api/v1/staff/shifts"), shift(ids.getFirst(), day, "06:00", "14:00"))
                .andExpect(status().isCreated());

        send(login("housekeeper"), get("/api/v1/staff/me/shifts?from=" + day + "&to=" + day))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value(ids.getFirst()));
    }

    @Test
    void nightAuditor_overnightShift_blocksTheNextMorning() throws Exception {
        String manager = login("manager");
        LocalDate night = LocalDate.now().plusDays(9);
        String employee = send(manager, post("/api/v1/staff/employees"), """
                {"firstName":"Dwayne","lastName":"Pruitt","department":"FRONT_OFFICE","position":"Night Auditor"}
                """)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int employeeId = JsonPath.read(employee, "$.id");

        send(manager, post("/api/v1/staff/shifts"), shift(employeeId, night, "23:00", "07:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endsNextDay").value(true));
        send(manager, post("/api/v1/staff/shifts"), shift(employeeId, night.plusDays(1), "06:00", "10:00"))
                .andExpect(status().isConflict());
        send(manager, post("/api/v1/staff/shifts"), shift(employeeId, night.plusDays(1), "07:00", "11:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endsNextDay").value(false));
    }

    private String shift(int employeeId, LocalDate day, String start, String end) {
        return """
            {"employeeId":%d,"date":"%s","startTime":"%s","endTime":"%s"}
            """.formatted(employeeId, day, start, end);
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
