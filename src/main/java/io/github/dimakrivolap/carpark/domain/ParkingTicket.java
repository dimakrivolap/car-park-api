package io.github.dimakrivolap.carpark.domain;

import java.time.Instant;

/** A vehicle currently occupying a space. {@code vehicleReg} is always in normalised form. */
public record ParkingTicket(String vehicleReg, VehicleType vehicleType, int spaceNumber, Instant timeIn) {
}
