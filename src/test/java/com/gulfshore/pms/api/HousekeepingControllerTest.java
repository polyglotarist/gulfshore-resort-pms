package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.HousekeepingController;
import com.gulfshore.pms.service.HousekeepingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HousekeepingController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "HOUSEKEEPER")
class HousekeepingControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean HousekeepingService housekeepingService;

    @Test
    @WithMockUser(username = "housekeeper@gulfshore.test", roles = "HOUSEKEEPER")
    void myTasks_usesTheLoggedInEmail() throws Exception {
        when(housekeepingService.getMyOpenTasks("housekeeper@gulfshore.test")).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/housekeeping/tasks/mine")).andExpect(status().isOk());
    }

    @Test
    void inspect_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(patch("/api/v1/housekeeping/tasks/1/inspect")).andExpect(status().isForbidden());
    }

    @Test
    void assign_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(patch("/api/v1/housekeeping/tasks/1/assign")
                .contentType(MediaType.APPLICATION_JSON).content("{\"employeeId\":4}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "RECEPTIONIST")
    void tasks_asReceptionist_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/housekeeping/tasks")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "RECEPTIONIST")
    void reportMaintenance_withoutNotes_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/housekeeping/maintenance")
                .contentType(MediaType.APPLICATION_JSON).content("{\"roomId\":1}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.notes").exists());
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void reportMaintenance_asGuest_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/housekeeping/maintenance")
                .contentType(MediaType.APPLICATION_JSON).content("{\"roomId\":1,\"notes\":\"Leak\"}"))
            .andExpect(status().isForbidden());
    }
}
