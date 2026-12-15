package com.gulfshore.pms.integration;

import com.gulfshore.pms.TestcontainersConfiguration;
import com.gulfshore.pms.config.demo.DemoReset;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The public demo profile against its own PostgreSQL container: the demo week is seeded, the one-tap logins work,
 * and a reset (always due here, reset-after = 0) throws away whatever visitors added.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdC1zZWNyZXQtZm9yLWxvY2FsLWFuZC1jaS0zMmI=",
        "app.demo.reset-after=PT0S",
        // unused: Testcontainers supplies the connection, but the profile's placeholders must resolve
        "DB_HOST=unused", "DB_NAME=unused", "DB_USERNAME=unused", "DB_PASSWORD=unused"
})
@ActiveProfiles("demo")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DemoProfileIT {

    @Autowired MockMvc mockMvc;
    @Autowired DemoReset demoReset;
    @Autowired GuestRepository guestRepository;
    @Autowired ReservationRepository reservationRepository;

    @Test
    void aReset_removesWhatVisitorsAdded_andPutsTheDemoWeekBack() throws Exception {
        long guests = guestRepository.count();
        long stays = reservationRepository.count();
        assertThat(guests).isEqualTo(14);

        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Visiting\",\"lastName\":\"Tester\",\"email\":\"visitor@example.com\",\"password\":\"Sunset2026!\"}"))
                .andExpect(status().isCreated());
        assertThat(guestRepository.count()).isEqualTo(guests + 1);

        demoReset.hourly();

        assertThat(guestRepository.count()).isEqualTo(guests);
        assertThat(reservationRepository.count()).isEqualTo(stays);
        login("visitor@example.com", "Sunset2026!").andExpect(status().isUnauthorized());
        login("receptionist@gulfshore.test", "Admin123!").andExpect(status().isOk());
    }

    @Test
    void everyOneTapLoginWorks() throws Exception {
        for (String role : new String[]{"admin", "manager", "receptionist", "housekeeper", "concierge", "fnb_staff", "spa_staff"}) {
            login(role + "@gulfshore.test", "Admin123!").andExpect(status().isOk());
        }
        login("amelia.hart@example.com", "Guest123!").andExpect(status().isOk());
        login("sofia.marchetti@example.com", "Guest123!").andExpect(status().isOk());
    }

    @Test
    void demoInfo_isPublic_andSaysWhenTheDataIsReset() throws Exception {
        mockMvc.perform(get("/api/v1/public/demo-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demo").value(true))
                .andExpect(jsonPath("$.nextResetAt").isNotEmpty());
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }
}
