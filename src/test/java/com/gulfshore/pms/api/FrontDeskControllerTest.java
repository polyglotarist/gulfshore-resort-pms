package com.gulfshore.pms.api;

import com.gulfshore.pms.config.JwtConfig;
import com.gulfshore.pms.config.SecurityConfig;
import com.gulfshore.pms.controller.FrontDeskController;
import com.gulfshore.pms.dto.response.FrontDeskBoardResponse;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.service.FrontDeskService;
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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FrontDeskController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "RECEPTIONIST")
class FrontDeskControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean FrontDeskService frontDeskService;

    @Test
    void checkOut_withUnpaidBalance_returns409() throws Exception {
        when(frontDeskService.checkOut(5L)).thenThrow(new BusinessRuleException("Folio has an unpaid balance of 867.47"));

        mockMvc.perform(post("/api/v1/front-desk/check-out/5"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value("Folio has an unpaid balance of 867.47"));
    }

    @Test
    void changeRoom_withoutRoomId_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/front-desk/reservations/5/room")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.roomId").exists());
    }

    @Test
    @WithMockUser(roles = "HOUSEKEEPER")
    void checkIn_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/front-desk/check-in/5"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CONCIERGE")
    void checkOut_asConcierge_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/front-desk/check-out/5"))
            .andExpect(status().isForbidden());
    }

    @Test
    void board_passesTheDate_andDefaultsToToday() throws Exception {
        LocalDate day = LocalDate.of(2026, 12, 24);
        when(frontDeskService.board(day)).thenReturn(new FrontDeskBoardResponse(day, List.of(), List.of(), List.of()));
        when(frontDeskService.board(null)).thenReturn(new FrontDeskBoardResponse(day.minusDays(1), List.of(), List.of(), List.of()));

        mockMvc.perform(get("/api/v1/front-desk/board?date=2026-12-24"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.date").value("2026-12-24"))
            .andExpect(jsonPath("$.arrivals").isArray());
        mockMvc.perform(get("/api/v1/front-desk/board"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.date").value("2026-12-23"));
    }

    @Test
    void board_withABadDate_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/front-desk/board?date=tomorrow"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "HOUSEKEEPER")
    void board_asHousekeeper_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/front-desk/board"))
            .andExpect(status().isForbidden());
    }
}
