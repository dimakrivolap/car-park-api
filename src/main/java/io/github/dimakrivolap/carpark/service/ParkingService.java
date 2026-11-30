package io.github.dimakrivolap.carpark.service;

import io.github.dimakrivolap.carpark.domain.Bill;
import io.github.dimakrivolap.carpark.domain.CarPark;
import io.github.dimakrivolap.carpark.domain.ChargeCalculator;
import io.github.dimakrivolap.carpark.domain.Occupancy;
import io.github.dimakrivolap.carpark.domain.ParkingTicket;
import io.github.dimakrivolap.carpark.domain.VehicleType;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

/** The use cases behind the API: ties the clock, the car park state and the pricing together. */
@Service
public class ParkingService {

    private final CarPark carPark;
    private final ChargeCalculator chargeCalculator;
    private final Clock clock;

    public ParkingService(CarPark carPark, ChargeCalculator chargeCalculator, Clock clock) {
        this.carPark = carPark;
        this.chargeCalculator = chargeCalculator;
        this.clock = clock;
    }

    public Occupancy occupancy() {
        return carPark.occupancy();
    }

    public ParkingTicket park(String vehicleReg, VehicleType vehicleType) {
        return carPark.park(vehicleReg, vehicleType, clock.instant());
    }

    /** Frees the vehicle's space and prices its stay from arrival until now. */
    public Bill billAndRelease(String vehicleReg) {
        ParkingTicket ticket = carPark.leave(vehicleReg);
        Instant timeOut = clock.instant();
        return new Bill(
                ticket.vehicleReg(),
                chargeCalculator.charge(ticket.vehicleType(), ticket.timeIn(), timeOut),
                ticket.timeIn(),
                timeOut);
    }
}
