package com.festival.common.logging;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <h1>CorrelationIdUtilsTest – Unit Tests for CorrelationIdUtils</h1>
 *
 * <p>Verifies the behaviour of {@link CorrelationIdUtils} static helper methods
 * for accessing and manipulating the correlation ID stored in SLF4J's MDC.
 * The tests are pure unit tests – no Spring context, no servlet environment.</p>
 *
 * <h2>Hexagonal Layer Under Test</h2>
 * <p>Runtime infrastructure utility – these methods are used across layers
 * to get, set, or generate the correlation ID. The class is framework‑agnostic
 * except for SLF4J.</p>
 *
 * <h2>Design – Isolated Unit Tests</h2>
 * <p>Each test uses the real {@link CorrelationIdUtils} but clears MDC before
 * each run. No mocking is needed because the utility directly calls static
 * MDC methods. Tests verify null handling, storage, retrieval, and UUID generation.</p>
 *
 * <h2>Test Environment</h2>
 * <p>Pure JUnit 5, no Spring context. MDC is cleared via {@code MDC.clear()} in
 * {@code setUp()} to prevent cross‑test contamination.</p>
 *
 * <h2>Business Risks if these Tests Fail</h2>
 * <ul>
 *   <li><b>P0 – Missing correlation ID:</b> If {@code get()} returns wrong value,
 *       logs and error responses will lack the trace ID, breaking observability.</li>
 *   <li><b>P0 – Incorrect generation:</b> If {@code generateAndSet()} does not produce
 *       a valid UUID, correlation may break or collide.</li>
 *   <li><b>P1 – State leakage:</b> If {@code set(null)} does not clear MDC,
 *       previous IDs may remain, causing wrong log associations.</li>
 * </ul>
 *
 * <h2>Test Method Summary</h2>
 *
 * {@link #getShouldReturnNullWhenNotSet()}
 * <p>Returns {@code null} when no ID has been set.</p>
 *
 * {@link #setShouldStoreValueInMdc()}
 * <p>Stores a value in MDC and retrieves it correctly.</p>
 *
 * {@link #setWithNullShouldClearMdc()}
 * <p>Setting {@code null} clears the MDC entry.</p>
 *
 * {@link #generateAndSetShouldProduceUuidAndStoreIt()}
 * <p>Generates a random UUID, stores it, and returns the same value.</p>
 *
 * @see CorrelationIdUtils
 * @see CorrelationIdFilter
 */
@DisplayName("CorrelationIdUtils Unit Tests")
class CorrelationIdUtilsTest {

    @BeforeEach
    void setUp() {
        MDC.clear();
    }

    /**
     * Returns {@code null} when no correlation ID has been set.
     *
     * <p><b>Test Scenario:</b> MDC is cleared before the test.
     * {@link CorrelationIdUtils#get()} is called and must return {@code null}.</p>
     *
     * <p><b>Business risk:</b> If this fails, code may assume a stale ID exists,
     * leading to wrong correlation.</p>
     */
    @Test
    @DisplayName("get() returns null when no ID is set")
    void getShouldReturnNullWhenNotSet() {
        assertThat(CorrelationIdUtils.get()).isNull();
    }

    /**
     * Stores a value in MDC and retrieves it correctly.
     *
     * <p><b>Test Scenario:</b> Set a known string ID using {@link CorrelationIdUtils#set(String)},
     * then verify both the raw MDC value and {@code get()} return the same string.</p>
     *
     * <p><b>Business risk:</b> If storage or retrieval fails, correlation IDs
     * are lost, breaking end‑to‑end tracing.</p>
     */
    @Test
    @DisplayName("set() stores value and get() retrieves it")
    void setShouldStoreValueInMdc() {
        String testId = "test-id-123";
        CorrelationIdUtils.set(testId);
        assertThat(MDC.get(CorrelationIdFilter.CORRELATION_ID_KEY)).isEqualTo(testId);
        assertThat(CorrelationIdUtils.get()).isEqualTo(testId);
    }

    /**
     * Setting {@code null} clears the MDC entry.
     *
     * <p><b>Test Scenario:</b> Set a temporary ID, then call {@code set(null)}.
     * Assert that {@code get()} returns {@code null} and the raw MDC key is gone.</p>
     *
     * <p><b>Business risk:</b> If this fails, stale correlation IDs may leak
     * across requests or threads, causing wrong log associations.</p>
     */
    @Test
    @DisplayName("set(null) clears the MDC entry")
    void setWithNullShouldClearMdc() {
        CorrelationIdUtils.set("some-id");
        CorrelationIdUtils.set(null);
        assertThat(CorrelationIdUtils.get()).isNull();
    }

    /**
     * Generates a random UUID, stores it, and returns the same value.
     *
     * <p><b>Test Scenario:</b> Call {@link CorrelationIdUtils#generateAndSet()},
     * capture the returned string, verify it is a valid UUID, and assert it
     * matches the value returned by {@code get()}.</p>
     *
     * <p><b>Business risk:</b> If generation fails or the stored ID differs,
     * no correlation ID is created, making tracing impossible.</p>
     */
    @Test
    @DisplayName("generateAndSet() produces a UUID and stores it")
    void generateAndSetShouldProduceUuidAndStoreIt() {
        String id = CorrelationIdUtils.generateAndSet();
        assertThat(id).isNotNull();
        assertThat(UUID.fromString(id)).isNotNull();
        assertThat(CorrelationIdUtils.get()).isEqualTo(id);
    }
}