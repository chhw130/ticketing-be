package com.ticketing.kopis;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(KopisProperties.class)
public class KopisConfig {
}
