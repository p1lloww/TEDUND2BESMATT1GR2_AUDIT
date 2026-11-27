package br.edu.ucsal.as.scea.shared.time;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Single clock of the application, in the institution's time zone.
 *
 * <p>Services ask for "today" with {@code LocalDate.now(clock)} instead of {@code LocalDate.now()},
 * so tests can use a fixed date.
 */
@Configuration
public class ClockConfig {

    public static final ZoneId ZONE = ZoneId.of("America/Bahia");

    @Bean
    public Clock clock() {
        return Clock.system(ZONE);
    }
}
