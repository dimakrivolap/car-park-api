package io.github.dimakrivolap.carpark.domain;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * Works out what a stay costs. Pure: no state, no clock, no framework.
 *
 * <p>Rule: each whole minute parked is charged at the vehicle type's rate, and every completed
 * five minutes adds a flat surcharge. Partial minutes are not charged.
 */
public final class ChargeCalculator {

    static final long SURCHARGE_PENCE = 100;
    static final long SURCHARGE_INTERVAL_MINUTES = 5;

    /**
     * @return the charge in pounds, always with two decimal places
     * @throws IllegalArgumentException if {@code timeOut} is before {@code timeIn}
     */
    public BigDecimal charge(VehicleType vehicleType, Instant timeIn, Instant timeOut) {
        if (timeOut.isBefore(timeIn)) {
            throw new IllegalArgumentException("timeOut " + timeOut + " is before timeIn " + timeIn);
        }
        long minutes = Duration.between(timeIn, timeOut).toMinutes();
        long pence = minutes * vehicleType.pencePerMinute()
                + (minutes / SURCHARGE_INTERVAL_MINUTES) * SURCHARGE_PENCE;
        return BigDecimal.valueOf(pence, 2);
    }
}
