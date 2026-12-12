package ro.rorosoftware.phygitalhub;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Ceasul aplicației, injectabil ca testele să poată simula trecerea timpului (perioadele questurilor). */
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
