package io.github.dimakrivolap.carpark.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CarParkTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void startsEmpty() {
        CarPark carPark = new CarPark(3);

        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(3, 0));
    }

    @Test
    void rejectsACapacityBelowOne() {
        assertThatThrownBy(() -> new CarPark(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parksInTheLowestNumberedFreeSpace() {
        CarPark carPark = new CarPark(3);

        assertThat(carPark.park("AAA", VehicleType.SMALL, NOW).spaceNumber()).isEqualTo(1);
        assertThat(carPark.park("BBB", VehicleType.LARGE, NOW).spaceNumber()).isEqualTo(2);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(1, 2));
    }

    @Test
    void ticketRecordsWhatWasParkedAndWhen() {
        CarPark carPark = new CarPark(1);

        ParkingTicket ticket = carPark.park("AAA", VehicleType.MEDIUM, NOW);

        assertThat(ticket).isEqualTo(new ParkingTicket("AAA", VehicleType.MEDIUM, 1, NOW));
    }

    @Test
    void reusesAFreedSpaceBeforeHigherNumberedOnes() {
        CarPark carPark = new CarPark(3);
        carPark.park("AAA", VehicleType.SMALL, NOW);
        carPark.park("BBB", VehicleType.SMALL, NOW);

        carPark.leave("AAA");

        assertThat(carPark.park("CCC", VehicleType.SMALL, NOW).spaceNumber()).isEqualTo(1);
    }

    @Test
    void leavingFreesTheSpaceAndReturnsTheTicket() {
        CarPark carPark = new CarPark(2);
        ParkingTicket parked = carPark.park("AAA", VehicleType.SMALL, NOW);

        ParkingTicket left = carPark.leave("AAA");

        assertThat(left).isEqualTo(parked);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(2, 0));
    }

    @Test
    void rejectsParkingWhenFull() {
        CarPark carPark = new CarPark(1);
        carPark.park("AAA", VehicleType.SMALL, NOW);

        assertThatThrownBy(() -> carPark.park("BBB", VehicleType.SMALL, NOW))
                .isInstanceOf(CarParkFullException.class);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(0, 1));
    }

    @Test
    void rejectsParkingTheSameVehicleTwice() {
        CarPark carPark = new CarPark(2);
        carPark.park("AAA", VehicleType.SMALL, NOW);

        assertThatThrownBy(() -> carPark.park("AAA", VehicleType.LARGE, NOW))
                .isInstanceOf(VehicleAlreadyParkedException.class);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(1, 1));
    }

    @Test
    void aDuplicateIsReportedAsADuplicateEvenWhenFull() {
        CarPark carPark = new CarPark(1);
        carPark.park("AAA", VehicleType.SMALL, NOW);

        assertThatThrownBy(() -> carPark.park("AAA", VehicleType.SMALL, NOW))
                .isInstanceOf(VehicleAlreadyParkedException.class);
    }

    @Test
    void rejectsAVehicleLeavingThatIsNotParked() {
        CarPark carPark = new CarPark(1);

        assertThatThrownBy(() -> carPark.leave("AAA")).isInstanceOf(VehicleNotParkedException.class);
    }

    @Test
    void aVehicleCannotLeaveTwice() {
        CarPark carPark = new CarPark(1);
        carPark.park("AAA", VehicleType.SMALL, NOW);
        carPark.leave("AAA");

        assertThatThrownBy(() -> carPark.leave("AAA")).isInstanceOf(VehicleNotParkedException.class);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(1, 0));
    }

    @Test
    void treatsRegistrationsAsTheSameRegardlessOfCaseAndSpacing() {
        CarPark carPark = new CarPark(2);

        ParkingTicket ticket = carPark.park(" ab12 cde ", VehicleType.SMALL, NOW);

        assertThat(ticket.vehicleReg()).isEqualTo("AB12CDE");
        assertThatThrownBy(() -> carPark.park("AB12CDE", VehicleType.SMALL, NOW))
                .isInstanceOf(VehicleAlreadyParkedException.class);
        assertThat(carPark.leave("Ab12Cde").vehicleReg()).isEqualTo("AB12CDE");
    }

    @Test
    void neverOverAllocatesWhenManyVehiclesArriveAtOnce() throws InterruptedException {
        int capacity = 50;
        int arrivals = 400;
        CarPark carPark = new CarPark(capacity);
        Set<Integer> spacesGiven = ConcurrentHashMap.newKeySet();
        AtomicInteger duplicatesOfASpace = new AtomicInteger();
        AtomicInteger turnedAway = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < arrivals; i++) {
                String reg = "REG" + i;
                executor.submit(() -> {
                    start.await();
                    try {
                        int space = carPark.park(reg, VehicleType.SMALL, NOW).spaceNumber();
                        if (!spacesGiven.add(space)) {
                            duplicatesOfASpace.incrementAndGet();
                        }
                    } catch (CarParkFullException e) {
                        turnedAway.incrementAndGet();
                    }
                    return null;
                });
            }
            start.countDown();
            executor.shutdown();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(duplicatesOfASpace).hasValue(0);
        assertThat(spacesGiven).hasSize(capacity);
        assertThat(turnedAway).hasValue(arrivals - capacity);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(0, capacity));
    }

    @Test
    void onlyOneOfManySimultaneousArrivalsOfTheSameVehicleGetsIn() throws InterruptedException {
        CarPark carPark = new CarPark(10);
        AtomicInteger parked = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (String reg : List.of("AAA", "aaa", "A A A")) {
                for (int i = 0; i < 50; i++) {
                    executor.submit(() -> {
                        start.await();
                        try {
                            carPark.park(reg, VehicleType.SMALL, NOW);
                            parked.incrementAndGet();
                        } catch (VehicleAlreadyParkedException e) {
                            // expected for all but one
                        }
                        return null;
                    });
                }
            }
            start.countDown();
            executor.shutdown();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(parked).hasValue(1);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(9, 1));
    }

    @Test
    void aVehicleLeavingManyTimesAtOnceIsOnlyReleasedOnce() throws InterruptedException {
        CarPark carPark = new CarPark(10);
        carPark.park("AAA", VehicleType.SMALL, NOW);
        AtomicInteger released = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 100; i++) {
                executor.submit(() -> {
                    start.await();
                    try {
                        carPark.leave("AAA");
                        released.incrementAndGet();
                    } catch (VehicleNotParkedException e) {
                        // expected for all but one
                    }
                    return null;
                });
            }
            start.countDown();
            executor.shutdown();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(released).hasValue(1);
        assertThat(carPark.occupancy()).isEqualTo(new Occupancy(10, 0));
    }
}
