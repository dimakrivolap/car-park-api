package io.github.dimakrivolap.carpark.api;

import java.time.Instant;

public record ParkResponse(String vehicleReg, int spaceNumber, Instant timeIn) {
}
