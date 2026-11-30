package io.github.dimakrivolap.carpark.api;

import jakarta.validation.constraints.NotBlank;

public record BillRequest(@NotBlank String vehicleReg) {
}
