package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.DemoInfoController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DemoInfoController.class)
@Import({SecurityConfig.class, JwtConfig.class})
class DemoInfoControllerTest {

    @Autowired MockMvc mockMvc;

    @Test
    void outsideTheDemoProfile_itIsNotADemo() throws Exception {
        mockMvc.perform(get("/api/v1/public/demo-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demo").value(false))
                .andExpect(jsonPath("$.nextResetAt").doesNotExist());
    }
}
