package com.festival.tap.adapter.persistence.memory;

import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapEventPublishingPort;
import com.festival.tap.adapter.persistence.TapEventStoreContractTest;

/**
 * <h1>Concrete Contract Test for the In‑Memory Event Store (Stage‑1)</h1>
 *
 * <p>This class runs the full suite of contract tests defined in
 * {@link TapEventStoreContractTest} against the {@link InMemoryTapEventStore}
 * implementation. It verifies that the in‑memory event store satisfies all
 * mandatory behaviours required by the core ports
 * {@link TapEventPublishingPort} and {@link TapEventFetchingPort}.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Test Infrastructure – Integration Test for an Outbound Adapter</b></p>
 * <p>This test belongs to the same package as the adapter under test
 * ({@code com.festival.tap.adapter.persistence.memory}) and exercises the
 * adapter in isolation (no Spring context, no external dependencies). It
 * ensures that the in‑memory store correctly implements optimistic concurrency
 * control, idempotency, ordering, and all other contract obligations.</p>
 *
 * <h2>How This Test Works</h2>
 * <ol>
 *   <li>It creates a single instance of {@link InMemoryTapEventStore}.</li>
 *   <li>It provides that instance as both the write port and the read port
 *       to the inherited contract test.</li>
 *   <li>The contract test executes all test methods (e.g.,
 *       {@code shouldAppendAndFetch()}, {@code concurrentAppends_...})
 *       against this instance.</li>
 *   <li>If all tests pass, the in‑memory store is proven to be compliant
 *       with the core’s expectations.</li>
 * </ol>
 *
 * <p>Because the contract test is abstract, this concrete class is mandatory:
 * without it, the test runner would not know which implementation to test.
 * The same pattern will be used for Stage‑2 (PostgreSQL) and Stage‑3
 * (Kafka/read‑model) implementations, ensuring all event stores are
 * interchangeable.</p>
 *
 * <h2>Business Risk if This Test is Missing or Fails</h2>
 * <ul>
 *   <li><b>P0 – In‑memory store not contract‑compliant:</b> Without this test,
 *       a bug in the in‑memory implementation (e.g., broken concurrency control)
 *       could go undetected, breaking all higher‑level integration tests that
 *       rely on it as a mock for Stage‑1.</li>
 *   <li><b>P1 – False confidence for later stages:</b> If the in‑memory store
 *       passes but the contract tests are flawed, the same flawed tests would
 *       be reused for PostgreSQL and Kafka, potentially masking serious
 *       violations.</li>
 * </ul>
 *
 * <p><b>Note:</b> This test does <em>not</em> start a Spring context. It is a
 * pure JUnit test that runs in milliseconds, giving immediate feedback during
 * development. No additional test methods are needed here; all required
 * scenarios are already defined in the abstract contract class.</p>
 *
 * @see InMemoryTapEventStore
 * @see TapEventStoreContractTest
 * @see com.festival.tap.core.port.out.TapEventPublishingPort
 * @see com.festival.tap.core.port.out.TapEventFetchingPort
 */
public class InMemoryTapEventStoreTest extends TapEventStoreContractTest {

    private final InMemoryTapEventStore store = new InMemoryTapEventStore();

    /**
     * Returns the same in‑memory store instance for the write port.
     *
     * @return the store under test
     */
    @Override
    protected TapEventPublishingPort getPublishingPort() {
        return store;
    }

    /**
     * Returns the same in‑memory store instance for the read port.
     *
     * @return the store under test
     */
    @Override
    protected TapEventFetchingPort getFetchingPort() {
        return store;
    }
}