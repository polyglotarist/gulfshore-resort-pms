package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.StaffController;
import com.gulfshore.pms.service.StaffService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StaffController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "MANAGER")
class StaffControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean StaffService staffService;

    @Test
    void createEmployee_withoutDepartment_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/staff/employees").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Marisol","lastName":"Reyes","position":"Room Attendant"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.department").exists());
    }

    @Test
    void addShift_inThePast_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/staff/shifts").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"employeeId":1,"date":"2020-01-01","startTime":"07:00","endTime":"15:00"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.date").exists());
    }

    @Test
    @WithMockUser(roles = "RECEPTIONIST")
    void roster_asReceptionist_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/staff/shifts?from=2026-12-01&to=2026-12-07"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "housekeeper@gulfshore.test", roles = "HOUSEKEEPER")
    void myShifts_usesTheLoggedInEmail() throws Exception {
        when(staffService.getMyShifts(eq("housekeeper@gulfshore.test"), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/v1/staff/me/shifts?from=2026-12-01&to=2026-12-07"))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void myShifts_asGuest_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/staff/me/shifts?from=2026-12-01&to=2026-12-07"))
            .andExpect(status().isForbidden());
    }
}
