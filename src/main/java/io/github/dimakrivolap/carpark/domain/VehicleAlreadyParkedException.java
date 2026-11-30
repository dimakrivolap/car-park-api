package io.github.dimakrivolap.carpark.domain;

public class VehicleAlreadyParkedException extends RuntimeException {

    public VehicleAlreadyParkedException(String vehicleReg) {
        super("Vehicle " + vehicleReg + " is already parked");
    }
}
