package io.github.dimakrivolap.carpark.domain;

public class InvalidVehicleTypeException extends RuntimeException {

    public InvalidVehicleTypeException(int code) {
        super("vehicleType must be 1 (small), 2 (medium) or 3 (large), but was " + code);
    }
}
