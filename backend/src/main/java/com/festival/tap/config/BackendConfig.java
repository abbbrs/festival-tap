package com.festival.tap.config;

import com.festival.tap.core.port.out.PricingPort;
import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapEventPublishingPort;
import com.festival.tap.core.port.out.TapRegistryPort;
import com.festival.tap.core.port.out.TimeProviderPort;
import com.festival.tap.core.service.TapEventIngressService;
import com.festival.tap.core.service.TapService;
import com.festival.tap.core.service.TapUsageReportService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;

@Configuration
public class BackendConfig {

    @Bean
    public TapService tapService(TapRegistryPort tapRegistry) {
        return new TapService(tapRegistry);
    }

    @Bean
    public TapEventIngressService tapEventIngressService(
            TapRegistryPort tapRegistry,
            TapEventFetchingPort eventFetchingPort,
            TapEventPublishingPort eventPublishingPort) {
        return new TapEventIngressService(tapRegistry, eventFetchingPort, eventPublishingPort);
    }

    @Bean
    public TapUsageReportService tapUsageReportService(
            TapRegistryPort tapRegistry,
            TapEventFetchingPort eventFetchingPort,
            PricingPort pricingPort,
            TimeProviderPort timeProvider) {
        return new TapUsageReportService(tapRegistry, eventFetchingPort, pricingPort, timeProvider);
    }

    @Bean
    public TimeProviderPort timeProviderPort() {
        return new TimeProviderPort() {
            @Override
            public Instant now() {
                return TimeProviderPort.super.now();
            }
        };
    }
}