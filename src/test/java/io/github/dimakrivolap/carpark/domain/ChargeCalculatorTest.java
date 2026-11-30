package io.github.dimakrivolap.carpark.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChargeCalculatorTest {

    private static final Instant TIME_IN = Instant.parse("2026-01-01T10:00:00Z");

    private final ChargeCalculator calculator = new ChargeCalculator();

    @ParameterizedTest(name = "{0} parked for {1} costs £{2}")
    @CsvSource({
            // nothing is owed until a whole minute has passed
            "SMALL,  PT0S,      0.00",
            "LARGE,  PT59S,     0.00",
            // per-minute rate for each type
            "SMALL,  PT1M,      0.10",
            "MEDIUM, PT1M,      0.20",
            "LARGE,  PT1M,      0.40",
            // partial minutes are dropped
            "MEDIUM, PT1M59S,   0.20",
            // the £1 surcharge lands exactly on each completed 5 minutes
            "SMALL,  PT4M59S,   0.40",
            "SMALL,  PT5M,      1.50",
            "MEDIUM, PT9M59S,   2.80",
            "MEDIUM, PT10M,     4.00",
            "MEDIUM, PT12M59S,  4.40",
            "LARGE,  PT5M,      3.00",
            // longer stays
            "SMALL,  PT1H,     18.00",
            "LARGE,  PT24H,   864.00",
    })
    void chargesWholeMinutesPlusSurchargePerCompletedFiveMinutes(
            VehicleType type, Duration parkedFor, BigDecimal expected) {
        BigDecimal charge = calculator.charge(type, TIME_IN, TIME_IN.plus(parkedFor));

        assertThat(charge).isEqualByComparingTo(expected);
    }

    @Test
    void alwaysReturnsTwoDecimalPlaces() {
        assertThat(calculator.charge(VehicleType.SMALL, TIME_IN, TIME_IN).scale()).isEqualTo(2);
        assertThat(calculator.charge(VehicleType.SMALL, TIME_IN, TIME_IN.plus(Duration.ofMinutes(10))).scale())
                .isEqualTo(2);
    }

    @Test
    void rejectsLeavingBeforeArriving() {
        assertThatThrownBy(() -> calculator.charge(VehicleType.SMALL, TIME_IN, TIME_IN.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
