package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.PublicController;
import com.gulfshore.pms.dto.response.StayOptionResponse;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.service.PublicCatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** No @WithMockUser: the booking site's catalogue is for anyone. */
@WebMvcTest(PublicController.class)
@Import({SecurityConfig.class, JwtConfig.class})
class PublicControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean PublicCatalogService catalogService;

    @Test
    void stays_needNoLogin_andDefaultToTwoAdults() throws Exception {
        LocalDate in = LocalDate.now().plusDays(5);
        when(catalogService.search(eq(in), eq(in.plusDays(2)), eq(2), eq(0)))
                .thenReturn(List.of(new StayOptionResponse(1L, "GVK", "Gulf View King", "King bed", 2, 4, 2, List.of())));

        mockMvc.perform(get("/api/v1/public/stays").param("checkIn", in.toString()).param("checkOut", in.plusDays(2).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("GVK"))
                .andExpect(jsonPath("$[0].roomsLeft").value(4));
    }

    @Test
    void stays_withBadDates_explainWhy() throws Exception {
        when(catalogService.search(any(), any(), anyInt(), anyInt())).thenThrow(new BusinessRuleException("Check-in cannot be in the past"));

        mockMvc.perform(get("/api/v1/public/stays").param("checkIn", "2020-01-01").param("checkOut", "2020-01-03"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Check-in cannot be in the past"));
    }

    @Test
    void roomTypes_needNoLogin() throws Exception {
        mockMvc.perform(get("/api/v1/public/room-types")).andExpect(status().isOk());
    }
}
