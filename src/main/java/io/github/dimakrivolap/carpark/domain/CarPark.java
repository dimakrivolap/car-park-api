package io.github.dimakrivolap.carpark.domain;

import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;

/**
 * The in-memory state of the car park: which spaces are free and which vehicle is in which space.
 *
 * <p>Thread-safe. Every operation holds the same lock, so "is there a space / is this vehicle
 * already here" and the allocation that follows happen as one step.
 */
public final class CarPark {

    private final NavigableSet<Integer> freeSpaces = new TreeSet<>();
    private final Map<String, ParkingTicket> ticketsByReg = new HashMap<>();

    public CarPark(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1, but was " + capacity);
        }
        for (int space = 1; space <= capacity; space++) {
            freeSpaces.add(space);
        }
    }

    /**
     * Puts the vehicle in the lowest-numbered free space.
     *
     * @throws VehicleAlreadyParkedException if a vehicle with this registration is already parked
     * @throws CarParkFullException if there is no free space
     */
    public synchronized ParkingTicket park(String vehicleReg, VehicleType vehicleType, Instant timeIn) {
        String reg = normalise(vehicleReg);
        if (ticketsByReg.containsKey(reg)) {
            throw new VehicleAlreadyParkedException(reg);
        }
        Integer space = freeSpaces.pollFirst();
        if (space == null) {
            throw new CarParkFullException();
        }
        ParkingTicket ticket = new ParkingTicket(reg, vehicleType, space, timeIn);
        ticketsByReg.put(reg, ticket);
        return ticket;
    }

    /**
     * Frees the vehicle's space and returns the ticket it was holding.
     *
     * @throws VehicleNotParkedException if no vehicle with this registration is parked
     */
    public synchronized ParkingTicket leave(String vehicleReg) {
        String reg = normalise(vehicleReg);
        ParkingTicket ticket = ticketsByReg.remove(reg);
        if (ticket == null) {
            throw new VehicleNotParkedException(reg);
        }
        freeSpaces.add(ticket.spaceNumber());
        return ticket;
    }

    public synchronized Occupancy occupancy() {
        return new Occupancy(freeSpaces.size(), ticketsByReg.size());
    }

    /** "ab12 cde" and "AB12CDE" are the same vehicle. */
    private static String normalise(String vehicleReg) {
        return vehicleReg.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }
}
