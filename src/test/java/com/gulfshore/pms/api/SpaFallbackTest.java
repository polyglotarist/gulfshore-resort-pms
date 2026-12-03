package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.config.WebConfig;
import com.gulfshore.pms.controller.RoomController;
import com.gulfshore.pms.service.RoomService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The Angular app is served from classpath:/static (here a stand-in from src/test/resources). */
@WebMvcTest(RoomController.class)
@Import({SecurityConfig.class, JwtConfig.class, WebConfig.class})
@WithAnonymousUser
class SpaFallbackTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean RoomService roomService;

    @Test
    void root_servesTheAppWithoutLogin() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<app-root>")));
    }

    @Test
    void appRoute_afterBrowserRefresh_servesIndexHtml() throws Exception {
        mockMvc.perform(get("/housekeeping"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<app-root>")));
        mockMvc.perform(get("/reservations/42/folio"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<app-root>")));
    }

    @Test
    void realFile_isServedAsItself() throws Exception {
        mockMvc.perform(get("/assets/main.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("test bundle")));
    }

    @Test
    void missingFile_is404_notTheApp() throws Exception {
        mockMvc.perform(get("/assets/missing.js")).andExpect(status().isNotFound());
    }

    @Test
    void api_stillNeedsALogin() throws Exception {
        mockMvc.perform(get("/api/v1/rooms")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/no-such-thing")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void unknownApiPath_is404_notTheApp() throws Exception {
        mockMvc.perform(get("/api/v1/no-such-thing")).andExpect(status().isNotFound());
    }
}
