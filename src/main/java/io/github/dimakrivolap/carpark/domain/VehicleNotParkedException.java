package io.github.dimakrivolap.carpark.domain;

public class VehicleNotParkedException extends RuntimeException {

    public VehicleNotParkedException(String vehicleReg) {
        super("Vehicle " + vehicleReg + " is not parked here");
    }
}
