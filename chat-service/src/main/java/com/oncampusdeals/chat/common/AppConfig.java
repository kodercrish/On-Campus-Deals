package com.oncampusdeals.chat.common;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({ ServiceProperties.class, ChatProperties.class })
public class AppConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
