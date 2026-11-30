package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.GuestController;
import com.gulfshore.pms.service.GuestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GuestController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "RECEPTIONIST")
class GuestControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean GuestService guestService;

    @Test
    void create_withInvalidEmail_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/guests")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Amelia","lastName":"Hart","email":"not-an-email"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void anonymise_asReceptionist_returns403() throws Exception {
        mockMvc.perform(delete("/api/v1/guests/1"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void anonymise_asManager_returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/guests/1"))
            .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "HOUSEKEEPER")
    void search_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/guests"))
            .andExpect(status().isForbidden());
    }
}
