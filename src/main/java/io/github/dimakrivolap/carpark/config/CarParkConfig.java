package io.github.dimakrivolap.carpark.config;

import io.github.dimakrivolap.carpark.domain.CarPark;
import io.github.dimakrivolap.carpark.domain.ChargeCalculator;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the framework-free domain classes into the application. */
@Configuration(proxyBeanMethods = false)
public class CarParkConfig {

    /** The single car park instance: this bean is where the in-memory state lives. */
    @Bean
    CarPark carPark(@Value("${carpark.capacity}") int capacity) {
        return new CarPark(capacity);
    }

    @Bean
    ChargeCalculator chargeCalculator() {
        return new ChargeCalculator();
    }

    /** Injected rather than called statically so tests can control time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
