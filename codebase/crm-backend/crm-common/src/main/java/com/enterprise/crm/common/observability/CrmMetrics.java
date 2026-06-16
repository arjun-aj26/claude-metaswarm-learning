package com.enterprise.crm.common.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@Getter
public class CrmMetrics {

    private final Counter apiRequestsTotal;
    private final Counter entityCreatedTotal;
    private final Counter entityConvertedTotal;
    private final Timer   apiRequestDuration;

    public CrmMetrics(MeterRegistry registry) {
        this.apiRequestsTotal = Counter.builder("crm.api.requests.total")
                .description("Total API requests")
                .register(registry);

        this.entityCreatedTotal = Counter.builder("crm.entity.created.total")
                .description("Total CRM entities created")
                .register(registry);

        this.entityConvertedTotal = Counter.builder("crm.entity.converted.total")
                .description("Total lead-to-account conversions")
                .register(registry);

        this.apiRequestDuration = Timer.builder("crm.api.request.duration")
                .description("API request duration")
                .publishPercentiles(0.5, 0.95, 0.99)
                .maximumExpectedValue(Duration.ofSeconds(10))
                .register(registry);
    }

    public void recordRequest(String module, String method, int status) {
        Counter.builder("crm.api.requests.total")
               .tag("module", module)
               .tag("method", method)
               .tag("status", String.valueOf(status))
               .register(io.micrometer.core.instrument.Metrics.globalRegistry)
               .increment();
    }

    public void recordEntityCreated(String entityType) {
        Counter.builder("crm.entity.created.total")
               .tag("type", entityType)
               .register(io.micrometer.core.instrument.Metrics.globalRegistry)
               .increment();
    }
}
