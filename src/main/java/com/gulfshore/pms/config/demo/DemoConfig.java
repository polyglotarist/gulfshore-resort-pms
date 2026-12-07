package com.gulfshore.pms.config.demo;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.time.Clock;

/** app.demo-data=true (on in the local profile, off in tests): every service gets the {@link DemoClock}. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty("app.demo-data")
class DemoConfig {

    @Bean
    @Primary
    DemoClock demoClock() {
        return new DemoClock(Clock.systemDefaultZone());
    }
}
