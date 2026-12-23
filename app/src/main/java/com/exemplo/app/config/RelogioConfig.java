package com.exemplo.app.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class RelogioConfig {

    /** O relógio e o fuso do computador. */
    @Bean
    Clock relogio() {
        return Clock.systemDefaultZone();
    }
}
