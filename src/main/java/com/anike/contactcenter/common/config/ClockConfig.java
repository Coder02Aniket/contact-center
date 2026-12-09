package com.anike.contactcenter.common.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * Injected everywhere a timestamp is created so tests can move time without
     * sleeping, which matters for expiry and reuse-detection assertions.
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
