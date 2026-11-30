package io.github.dimakrivolap.carpark.domain;

public class CarParkFullException extends RuntimeException {

    public CarParkFullException() {
        super("The car park is full");
    }
}
