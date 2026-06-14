package com.festival.common.config;

import com.festival.common.logging.CorrelationIdFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * <h1>Shared Common Auto‑Configuration</h1>
 *
 * <p>This class is a Spring Boot {@link AutoConfiguration} that automatically
 * registers cross‑cutting infrastructure components whenever the {@code common}
 * module is present on the classpath. It eliminates the need for each consuming
 * module (e.g., {@code backend}, future microservices) to manually declare these
 * beans.</p>
 *
 * <p>The following beans are registered:</p>
 * <ul>
 *   <li>{@link CorrelationIdFilter} – injects a correlation ID into MDC and
 *       HTTP response headers for every request.</li>
 * </ul>
 *
 * <p><b>Note:</b> The global exception handler is no longer provided by this
 * module. Each application module (e.g., {@code backend}) must provide its own
 * {@code @RestControllerAdvice} to map its domain‑specific exceptions. The
 * {@code common} module only supplies the base exception class {@code FestivalException}
 * and the {@code ApiError} DTO.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p>Infrastructure – configuration and wiring. This class is part of the
 * {@code common} module's auto‑configuration mechanism. It lives in the
 * infrastructure layer and is responsible for assembling runtime components
 * without the consuming application having to know about them.</p>
 *
 * <h2>How Auto‑Configuration Works</h2>
 * <p>Spring Boot’s auto‑configuration scans for classes annotated with
 * {@code @AutoConfiguration} in the {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}
 * file (or via the legacy {@code spring.factories}). When the {@code common}
 * module is included as a dependency, these beans are automatically created
 * unless the user explicitly excludes them.</p>
 *
 * <p>The {@code common} module's {@code src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}
 * must contain:</p>
 * <pre>
 * com.festival.common.config.SharedCommonAutoConfiguration
 * </pre>
 *
 * <h2>Business Risk if This Configuration Is Missing</h2>
 * <ul>
 *   <li><b>No correlation ID:</b> Logs would lack the {@code requestId},
 *       making request tracing impossible.</li>
 *   <li><b>Manual setup overhead:</b> Every module would have to duplicate the
 *       filter definition, violating DRY and increasing maintenance cost.</li>
 * </ul>
 *
 * <h2>Example: How to Exclude This Configuration (If Needed)</h2>
 * <p>If a module depends on {@code common} but does not want these beans
 * (e.g., a non‑web library), you can exclude it in the consuming module's
 * {@code application.properties}:</p>
 * <pre>
 * spring.autoconfigure.exclude=com.festival.common.config.SharedCommonAutoConfiguration
 * </pre>
 *
 * @see CorrelationIdFilter
 * @see org.springframework.boot.autoconfigure.AutoConfiguration
 */
@AutoConfiguration
public class SharedCommonAutoConfiguration {

    /**
     * Registers the {@link CorrelationIdFilter} as a Spring bean.
     * This filter intercepts every HTTP request and ensures a correlation ID
     * is available in MDC and response headers.
     *
     * @return a new instance of {@code CorrelationIdFilter}
     */
    @Bean
    public CorrelationIdFilter correlationIdFilter() {
        return new CorrelationIdFilter();
    }
}