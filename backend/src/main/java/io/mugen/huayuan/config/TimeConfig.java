package io.mugen.huayuan.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

    @Bean // Clock belongs to the JDK, so we cannot put @Component on it
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
