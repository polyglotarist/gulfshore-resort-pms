package com.gulfshore.pms.integration;

import com.gulfshore.pms.TestcontainersConfiguration;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;

/** A whole guest stay over real HTTP against a real database, the way a client would call it. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class GuestJourneyIT {

    @LocalServerPort int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.basePath = "/api/v1";
    }

    private String login(String email) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "password", "Admin123!"))
                .post("/auth/login")
                .then().statusCode(200)
                .extract().path("accessToken");
    }

    @Test
    void bookCheckInChargePayCheckOut() {
        String desk = login("receptionist@gulfshore.test");
        String manager = login("manager@gulfshore.test");
        LocalDate today = LocalDate.now();

        // 1. Create a guest
        long guestId = given().auth().oauth2(desk).contentType(ContentType.JSON)
                .body(Map.of("firstName", "Journey", "lastName", "Tester",
                        "email", "journey-" + System.nanoTime() + "@example.com"))
                .post("/guests")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");

        // 2. Book a Gulf View King (room type 1) for two nights from today
        long reservationId = given().auth().oauth2(desk).contentType(ContentType.JSON)
                .body(Map.of("guestId", guestId, "roomTypeId", 1,
                        "checkIn", today.toString(), "checkOut", today.plusDays(2).toString(),
                        "adults", 2, "children", 0, "ratePlan", "BEST_AVAILABLE"))
                .post("/reservations")
                .then().statusCode(201)
                .body("status", equalTo("CONFIRMED"))
                .extract().jsonPath().getLong("id");

        // 3. Check in: room charge posted, key issued
        String roomNumber = given().auth().oauth2(desk)
                .post("/front-desk/check-in/" + reservationId)
                .then().statusCode(200)
                .body("reservation.status", equalTo("CHECKED_IN"))
                .body("keyCardCode", startsWith("KEY-"))
                .extract().path("reservation.roomNumber");

        // 4. Check-out is refused while the bill is unpaid
        given().auth().oauth2(desk)
                .post("/front-desk/check-out/" + reservationId)
                .then().statusCode(409);

        // 5. Minibar charge, then pay the full balance
        long folioId = given().auth().oauth2(desk)
                .get("/folios/by-reservation/" + reservationId)
                .then().statusCode(200)
                .extract().jsonPath().getLong("id");

        String balance = given().auth().oauth2(desk).contentType(ContentType.JSON)
                .body(Map.of("outlet", "MINIBAR", "description", "Sparkling water", "amount", 9.00))
                .post("/folios/" + folioId + "/charges")
                .then().statusCode(200)
                .extract().jsonPath().getString("balance");

        given().auth().oauth2(desk).contentType(ContentType.JSON)
                .body(Map.of("method", "CARD", "amount", new BigDecimal(balance), "cardToken", "tok_visa"))
                .post("/folios/" + folioId + "/payments")
                .then().statusCode(200)
                .body("balance", equalTo(0.0f));

        // 6. Check out
        given().auth().oauth2(desk)
                .post("/front-desk/check-out/" + reservationId)
                .then().statusCode(200)
                .body("status", equalTo("CHECKED_OUT"));

        // 7. Housekeeping got a departure clean for that room
        given().auth().oauth2(manager)
                .get("/housekeeping/tasks?status=PENDING&size=100")
                .then().statusCode(200)
                .body("content.findAll { it.roomNumber == '" + roomNumber + "' }.type", hasItem("DEPARTURE_CLEAN"));
    }

    @Test
    void guestCannotSeeSomeoneElsesReservation() {
        String desk = login("receptionist@gulfshore.test");
        String guestUser = login("guest@gulfshore.test");

        long guestId = given().auth().oauth2(desk).contentType(ContentType.JSON)
                .body(Map.of("firstName", "Other", "lastName", "Person",
                        "email", "other-" + System.nanoTime() + "@example.com"))
                .post("/guests").then().statusCode(201).extract().jsonPath().getLong("id");

        long reservationId = given().auth().oauth2(desk).contentType(ContentType.JSON)
                .body(Map.of("guestId", guestId, "roomTypeId", 1,
                        "checkIn", LocalDate.now().plusDays(60).toString(),
                        "checkOut", LocalDate.now().plusDays(61).toString(),
                        "adults", 1, "children", 0, "ratePlan", "BEST_AVAILABLE"))
                .post("/reservations").then().statusCode(201).extract().jsonPath().getLong("id");

        given().auth().oauth2(guestUser)
                .get("/reservations/" + reservationId)
                .then().statusCode(403);
    }

    @Test
    void noToken_returns401() {
        given().get("/reservations?guestId=1").then().statusCode(401);
    }
}
