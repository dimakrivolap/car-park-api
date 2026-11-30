package io.github.dimakrivolap.carpark.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** What a vehicle owes for a finished stay. {@code charge} is in pounds. */
public record Bill(String vehicleReg, BigDecimal charge, Instant timeIn, Instant timeOut) {
}
