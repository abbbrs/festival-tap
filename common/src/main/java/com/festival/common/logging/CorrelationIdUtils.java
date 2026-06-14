package com.festival.common.logging;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * <h1>Static Helper for Correlation ID Access</h1>
 *
 * <p>This utility class provides convenient static methods to interact with the
 * correlation ID stored in SLF4J's {@link MDC} (Mapped Diagnostic Context).
 * The correlation ID is originally set by {@link CorrelationIdFilter} under the
 * key {@value CorrelationIdFilter#CORRELATION_ID_KEY}.</p>
 *
 * <p>Using this helper instead of direct {@code MDC.get()} calls ensures that:
 * <ul>
 *   <li>The MDC key is centralised and typed (no magic strings).</li>
 *   <li>Future changes to the key name propagate automatically.</li>
 *   <li>Code remains readable and maintainable.</li>
 * </ul>
 * </p>
 *
 * <h2>Hexagonal Role</h2>
 * <p>Runtime infrastructure – a pure utility class with no external dependencies
 * (except SLF4J). It is part of the {@code common} module and can be safely used
 * in any layer (domain, application, infrastructure) without violating hexagonal
 * boundaries.</p>
 *
 * <h2>Typical Usage Scenarios</h2>
 * <ul>
 *   <li><b>In application services or domain entities (rare):</b> Use {@link #get()}
 *       to retrieve the current request ID for logging business events.</li>
 *   <li><b>In custom components that need to propagate the ID to external systems:</b>
 *       Use {@link #get()} to read the ID and include it in outgoing messages or
 *       HTTP headers.</li>
 *   <li><b>In background threads or asynchronous tasks:</b> Capture the ID before
 *       starting the async task using {@link #get()}, then manually restore it
 *       using {@link #set(String)} inside the new thread (MDC is thread‑local).</li>
 *   <li><b>When generating a new ID manually:</b> Use {@link #generateAndSet()}
 *       to create a fresh UUID and store it in MDC in one step.</li>
 * </ul>
 *
 * <h2>Important: MDC Is Thread‑Local</h2>
 * <p>The {@link MDC} stores values per thread. When a request is processed,
 * the filter sets the ID on the request‑handling thread. If you spawn a new
 * thread (e.g., using {@link CompletableFuture} or an executor), the correlation
 * ID will <b>not</b> be automatically carried over. To propagate it, capture
 * the ID before starting the async task and restore it inside the new thread:</p>
 * <pre>{@code
 * String requestId = CorrelationIdUtils.get();
 * CompletableFuture.runAsync(() -> {
 *     CorrelationIdUtils.set(requestId);
 *     try {
 *         // ... do work ...
 *     } finally {
 *         CorrelationIdUtils.set(null); // or MDC.remove
 *     }
 * });
 * }</pre>
 *
 * <h2>Business Risk if Misused</h2>
 * <ul>
 *   <li><b>Leaking the ID across threads:</b> If an async task does not set the
 *       ID, logs from that task will lack correlation, making debugging hard.</li>
 *   <li><b>Overwriting a valid ID:</b> Using {@link #set(String)} arbitrarily
 *       inside a request‑handling thread could break the existing correlation
 *       established by the filter. Prefer {@link #generateAndSet()} only in
 *       contexts where no ID exists (e.g., scheduled jobs or message consumers).</li>
 *   <li><b>Assuming the ID is always present:</b> In some execution contexts
 *       (e.g., standalone tests, batch jobs, Kafka consumers without a filter),
 *       {@link #get()} may return {@code null}. Code should handle that case
 *       gracefully.</li>
 * </ul>
 *
 * <h2>Example: Using the Helper in a Service</h2>
 * <pre>{@code
 * public class BillingService {
 *     private final Logger log = LoggerFactory.getLogger(BillingService.class);
 *
 *     public void processPayment(UUID dispenserId, BigDecimal amount) {
 *         String requestId = CorrelationIdUtils.get();
 *         log.info("Processing payment for dispenser {} with requestId: {}", dispenserId, requestId);
 *         // ... business logic ...
 *     }
 * }
 * }</pre>
 *
 * @see CorrelationIdFilter
 * @see MDC
 */
public final class CorrelationIdUtils {

    private CorrelationIdUtils() {
        // Private constructor to prevent instantiation (utility class pattern)
    }

    /**
     * Returns the current correlation ID from MDC.
     *
     * <p>If no ID has been set (e.g., outside an HTTP request, in a test, or
     * before the filter executes), this method returns {@code null}. Callers
     * should handle the null case gracefully, for example by generating a
     * fallback ID or logging a warning.</p>
     *
     * @return the correlation ID stored under the key
     *         {@value CorrelationIdFilter#CORRELATION_ID_KEY}, or {@code null}
     *         if none is present in the current thread's MDC
     *
     * @see MDC#get(String)
     */
    public static String get() {
        return MDC.get(CorrelationIdFilter.CORRELATION_ID_KEY);
    }

    /**
     * Sets the correlation ID into MDC, replacing any existing value.
     *
     * <p>Use this method with caution inside request‑handling threads, as it
     * overwrites the ID set by {@link CorrelationIdFilter}. Typical use cases:</p>
     * <ul>
     *   <li>Restoring a captured ID in an asynchronous thread (see class Javadoc).</li>
     *   <li>Injecting a custom ID in a test or batch processing context.</li>
     *   <li>Generating a new ID for a message consumer that lacks an HTTP request.</li>
     * </ul>
     *
     * @param correlationId the correlation ID to store (may be {@code null},
     *                      which effectively removes the entry)
     *
     * @see MDC#put(String, String)
     */
    public static void set(String correlationId) {
        MDC.put(CorrelationIdFilter.CORRELATION_ID_KEY, correlationId);
    }

    /**
     * Generates a new random UUID, stores it in MDC, and returns it.
     *
     * <p>This is a convenience method that combines {@link UUID#randomUUID()}
     * and {@link #set(String)}. It is particularly useful in environments
     * where no correlation ID exists yet (e.g., scheduled jobs, Kafka consumers,
     * or when starting a new logical request outside an HTTP filter).</p>
     *
     * <p><b>Note:</b> This method will overwrite any existing correlation ID
     * in the current thread's MDC. Do not call it inside an HTTP request after
     * the filter has already set an ID, unless you intentionally want to replace
     * it (which is rarely needed).</p>
     *
     * @return the newly generated UUID as a string (e.g., "550e8400-e29b-41d4-a716-446655440000")
     *
     * @see UUID#randomUUID()
     * @see #set(String)
     */
    public static String generateAndSet() {
        String id = UUID.randomUUID().toString();
        set(id);
        return id;
    }
}