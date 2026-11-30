package io.github.dimakrivolap.carpark.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VehicleTypeTest {

    @Test
    void mapsEachCodeToItsTypeAndRate() {
        assertThat(VehicleType.fromCode(1)).isEqualTo(VehicleType.SMALL);
        assertThat(VehicleType.fromCode(2)).isEqualTo(VehicleType.MEDIUM);
        assertThat(VehicleType.fromCode(3)).isEqualTo(VehicleType.LARGE);

        assertThat(VehicleType.SMALL.pencePerMinute()).isEqualTo(10);
        assertThat(VehicleType.MEDIUM.pencePerMinute()).isEqualTo(20);
        assertThat(VehicleType.LARGE.pencePerMinute()).isEqualTo(40);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 4, -1, Integer.MAX_VALUE})
    void rejectsUnknownCodes(int code) {
        assertThatThrownBy(() -> VehicleType.fromCode(code))
                .isInstanceOf(InvalidVehicleTypeException.class)
                .hasMessageContaining(String.valueOf(code));
    }
}
