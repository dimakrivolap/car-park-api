package io.github.dimakrivolap.carpark.domain;

/** A consistent snapshot of how many spaces are free and taken. */
public record Occupancy(int availableSpaces, int occupiedSpaces) {
}
