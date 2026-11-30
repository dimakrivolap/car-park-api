package io.github.dimakrivolap.carpark.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param capacity total number of spaces; set with {@code carpark.capacity}
 */
@Validated
@ConfigurationProperties("carpark")
public record CarParkProperties(@Min(1) int capacity) {
}
