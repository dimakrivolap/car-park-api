package io.github.dimakrivolap.carpark;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Drives the real application over HTTP (via MockMvc) with a two-space car park and a clock the
 * test controls. Each test gets a fresh application context, so each starts with an empty car park.
 */
@SpringBootTest(properties = "carpark.capacity=2")
@AutoConfigureMockMvc
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
class ParkingApiTest {

    @TestConfiguration
    static class FixedTime {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MutableClock clock;

    // --- GET /parking -------------------------------------------------------------------------

    @Test
    void anEmptyCarParkReportsEverySpaceAvailable() throws Exception {
        occupancy().andExpect(status().isOk())
                .andExpect(content().json("""
                        {"availableSpaces": 2, "occupiedSpaces": 0}""", JsonCompareMode.STRICT));
    }

    // --- POST /parking ------------------------------------------------------------------------

    @Test
    void parkingReturnsTheVehicleItsSpaceAndArrivalTimeAndTakesASpace() throws Exception {
        park("AB12CDE", 1).andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"vehicleReg": "AB12CDE", "spaceNumber": 1, "timeIn": "2026-01-01T10:00:00Z"}""",
                        JsonCompareMode.STRICT));

        occupancy().andExpect(content().json("""
                {"availableSpaces": 1, "occupiedSpaces": 1}""", JsonCompareMode.STRICT));
    }

    @Test
    void parkingTheSameVehicleTwiceIsAConflict() throws Exception {
        park("AB12CDE", 1).andExpect(status().isCreated());

        park("ab12 cde", 2).andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Vehicle AB12CDE is already parked"));

        occupancy().andExpect(jsonPath("$.occupiedSpaces").value(1));
    }

    @Test
    void parkingInAFullCarParkIsAConflictUntilSomeoneLeaves() throws Exception {
        park("AAA", 1).andExpect(status().isCreated()).andExpect(jsonPath("$.spaceNumber").value(1));
        park("BBB", 2).andExpect(status().isCreated()).andExpect(jsonPath("$.spaceNumber").value(2));

        park("CCC", 3).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The car park is full"));

        // the freed space is the first available one again
        bill("AAA").andExpect(status().isOk());
        park("CCC", 3).andExpect(status().isCreated()).andExpect(jsonPath("$.spaceNumber").value(1));
        occupancy().andExpect(content().json("""
                {"availableSpaces": 0, "occupiedSpaces": 2}""", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "not json",
            "{}",
            "[]",
            """
            {"vehicleType": 1}""",
            """
            {"vehicleReg": "AB12CDE"}""",
            """
            {"vehicleReg": null, "vehicleType": 1}""",
            """
            {"vehicleReg": "", "vehicleType": 1}""",
            """
            {"vehicleReg": "   ", "vehicleType": 1}""",
            """
            {"vehicleReg": "AB12CDE", "vehicleType": null}""",
            """
            {"vehicleReg": "AB12CDE", "vehicleType": 0}""",
            """
            {"vehicleReg": "AB12CDE", "vehicleType": 4}""",
            """
            {"vehicleReg": "AB12CDE", "vehicleType": -1}""",
            """
            {"vehicleReg": "AB12CDE", "vehicleType": "large"}""",
            // the right value in the wrong JSON type is not converted
            """
            {"vehicleReg": "AB12CDE", "vehicleType": "2"}""",
            """
            {"vehicleReg": "AB12CDE", "vehicleType": 2.7}""",
            """
            {"vehicleReg": "AB12CDE", "vehicleType": true}""",
    })
    void aBadParkRequestIsRejectedAndTakesNoSpace(String body) throws Exception {
        mvc.perform(post("/parking").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        occupancy().andExpect(jsonPath("$.occupiedSpaces").value(0));
    }

    @Test
    void aValidationFailureNamesTheOffendingField() throws Exception {
        mvc.perform(post("/parking").contentType(MediaType.APPLICATION_JSON).content("""
                        {"vehicleReg": "", "vehicleType": 1}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.vehicleReg").exists())
                .andExpect(jsonPath("$.errors.vehicleType").doesNotExist());
    }

    @Test
    void anUnknownVehicleTypeSaysWhichTypesAreAllowed() throws Exception {
        park("AB12CDE", 4).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("vehicleType must be 1 (small), 2 (medium) or 3 (large), but was 4"));
    }

    // --- POST /parking/bill -------------------------------------------------------------------

    @Test
    void billingChargesForTheTimeParkedAndFreesTheSpace() throws Exception {
        park("AB12CDE", 2).andExpect(status().isCreated());
        clock.advance(Duration.ofMinutes(12).plusSeconds(59));

        // medium: 12 whole minutes x £0.20 + 2 completed five-minute blocks x £1
        bill("AB12CDE").andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "vehicleReg": "AB12CDE",
                          "vehicleCharge": 4.40,
                          "timeIn": "2026-01-01T10:00:00Z",
                          "timeOut": "2026-01-01T10:12:59Z"
                        }""", JsonCompareMode.STRICT));

        occupancy().andExpect(content().json("""
                {"availableSpaces": 2, "occupiedSpaces": 0}""", JsonCompareMode.STRICT));
    }

    @Test
    void leavingStraightAwayCostsNothing() throws Exception {
        park("AB12CDE", 3).andExpect(status().isCreated());

        bill("AB12CDE").andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleCharge").value(0.0));
    }

    @Test
    void eachVehicleIsChargedAtItsOwnRateFromItsOwnArrivalTime() throws Exception {
        park("SMALL1", 1).andExpect(status().isCreated());
        clock.advance(Duration.ofMinutes(5));
        park("LARGE1", 3).andExpect(status().isCreated());
        clock.advance(Duration.ofMinutes(5));

        bill("SMALL1").andExpect(jsonPath("$.vehicleCharge").value(3.0)); // 10 x 0.10 + 2 x 1
        bill("LARGE1").andExpect(jsonPath("$.vehicleCharge").value(3.0)); //  5 x 0.40 + 1 x 1
    }

    @Test
    void aVehicleIsFoundRegardlessOfCaseAndSpacingInItsRegistration() throws Exception {
        park(" ab12 cde ", 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.vehicleReg").value("AB12CDE"));

        bill("Ab12Cde").andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleReg").value("AB12CDE"));
    }

    @Test
    void billingAVehicleThatIsNotParkedIsNotFound() throws Exception {
        bill("NOPE123").andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Vehicle NOPE123 is not parked here"));
    }

    @Test
    void aVehicleCannotBeBilledTwice() throws Exception {
        park("AB12CDE", 1).andExpect(status().isCreated());
        bill("AB12CDE").andExpect(status().isOk());

        bill("AB12CDE").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "not json",
            "{}",
            """
            {"vehicleReg": null}""",
            """
            {"vehicleReg": ""}""",
            """
            {"vehicleReg": "  "}""",
    })
    void aBadBillRequestIsRejected(String body) throws Exception {
        mvc.perform(post("/parking/bill").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    // --- helpers ------------------------------------------------------------------------------

    private ResultActions occupancy() throws Exception {
        return mvc.perform(get("/parking"));
    }

    private ResultActions park(String vehicleReg, int vehicleType) throws Exception {
        return mvc.perform(post("/parking").contentType(MediaType.APPLICATION_JSON).content("""
                {"vehicleReg": "%s", "vehicleType": %d}""".formatted(vehicleReg, vehicleType)));
    }

    private ResultActions bill(String vehicleReg) throws Exception {
        return mvc.perform(post("/parking/bill").contentType(MediaType.APPLICATION_JSON).content("""
                {"vehicleReg": "%s"}""".formatted(vehicleReg)));
    }
}
