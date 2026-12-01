package com.oncampusdeals.marketplace.common;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({ MinioProperties.class, ServiceProperties.class })
public class AppConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
