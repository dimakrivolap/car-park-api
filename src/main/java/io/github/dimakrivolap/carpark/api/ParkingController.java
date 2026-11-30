package io.github.dimakrivolap.carpark.api;

import io.github.dimakrivolap.carpark.domain.Bill;
import io.github.dimakrivolap.carpark.domain.Occupancy;
import io.github.dimakrivolap.carpark.domain.ParkingTicket;
import io.github.dimakrivolap.carpark.domain.VehicleType;
import io.github.dimakrivolap.carpark.service.ParkingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** HTTP in, HTTP out. Translates between the JSON shapes and the service; holds no logic. */
@RestController
@RequestMapping("/parking")
public class ParkingController {

    private final ParkingService parkingService;

    public ParkingController(ParkingService parkingService) {
        this.parkingService = parkingService;
    }

    @GetMapping
    public OccupancyResponse occupancy() {
        Occupancy occupancy = parkingService.occupancy();
        return new OccupancyResponse(occupancy.availableSpaces(), occupancy.occupiedSpaces());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParkResponse park(@Valid @RequestBody ParkRequest request) {
        VehicleType vehicleType = VehicleType.fromCode(request.vehicleType());
        ParkingTicket ticket = parkingService.park(request.vehicleReg(), vehicleType);
        return new ParkResponse(ticket.vehicleReg(), ticket.spaceNumber(), ticket.timeIn());
    }

    @PostMapping("/bill")
    public BillResponse bill(@Valid @RequestBody BillRequest request) {
        Bill bill = parkingService.billAndRelease(request.vehicleReg());
        return new BillResponse(bill.vehicleReg(), bill.charge(), bill.timeIn(), bill.timeOut());
    }
}
