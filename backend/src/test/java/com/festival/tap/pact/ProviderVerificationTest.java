package com.festival.tap.pact;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import com.festival.tap.adapter.persistence.memory.InMemoryTapRegistry;
import com.festival.tap.core.domain.Tap;
import com.festival.tap.core.port.in.TapEventIngressUseCase;
import com.festival.tap.core.port.in.command.TapEventCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <h1>Pact Provider Verification Test – beer-tap-backend</h1>
 *
 * <p>Verifies that the backend honours the consumer-driven contract defined by the
 * Angular frontend. The contract is loaded from the local file system using
 * {@link PactFolder}.</p>
 *
 * <p>The test uses the real {@link InMemoryTapRegistry} bean from the {@code stage-1}
 * profile. Each {@link State} method matches the exact provider state names from
 * the contract.</p>
 *
 * <hr>
 *
 * <h2>Test Methods (Interactions)</h2>
 * <p>The contract defines four interactions, each executed as a separate test case:</p>
 * <ol>
 *   <li><b>GET /api/v1/dispenser</b> – {@code "a request for all dispensers"}
 *       <br>Provider state: {@link #thereAreExistingDispensers()}</li>
 *   <li><b>GET /api/v1/dispenser/{id}/spending</b> – {@code "a request for spending report"}
 *       <br>Provider state: {@link #tapHasUsageHistory()}</li>
 *   <li><b>POST /api/v1/dispenser</b> – {@code "a request to create a dispenser"}
 *       <br>Provider state: {@link #noExistingDispensers()}</li>
 *   <li><b>PUT /api/v1/dispenser/{id}/status</b> – {@code "a request to open a tap"}
 *       <br>Provider state: {@link #tapIsClosed()}</li>
 * </ol>
 *
 * <hr>
 *
 * <h2>Known Issue: Datetime Matcher Format</h2>
 * <p>The current pact file uses the format string {@code "iso8601"} incorrectly.
 * To fix the spending report verification, update the consumer test to use the
 * correct datetime matcher:</p>
 * <pre>{@code
 * // In frontend/.../api.service.pact.spec.ts:
 * opened_at: datetime('2026-01-01T00:00:00Z', 'yyyy-MM-dd\'T\'HH:mm:ssZ')
 * }</pre>
 * <p>Then regenerate the pact file with {@code npm run pact}.</p>
 * <p>If you cannot regenerate immediately, manually edit the pact file and replace
 * {@code "format": "iso8601"} with {@code "format": "yyyy-MM-dd'T'HH:mm:ssZ"} for
 * the {@code opened_at} and {@code closed_at} fields.</p>
 *
 * @see <a href="https://docs.pact.io/">Pact Documentation</a>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("stage-1")
@Provider("beer-tap-backend")
@PactFolder("../frontend/beer-tap-ui/pacts")
@ExtendWith(SpringExtension.class)
public class ProviderVerificationTest {

    private static final Logger log = LoggerFactory.getLogger(ProviderVerificationTest.class);

    // Must match the exact ID used in the contract
    private static final String CONTRACT_TAP_ID = "123e4567-e89b-12d3-a456-426614174000";
    private static final double CONTRACT_FLOW_VOLUME = 0.064;

    @Autowired
    private InMemoryTapRegistry tapRegistry;

    @Autowired
    private TapEventIngressUseCase ingressUseCase;

    @LocalServerPort
    private int port;

    /**
     * Configures the Pact verification context to point to the dynamically assigned Spring Boot port.
     */
    @BeforeEach
    void setUpTarget(PactVerificationContext context) {
        if (context != null) {
            context.setTarget(new HttpTestTarget("localhost", port));
            log.info("🔗 Pact verification context targeted to localhost:{}", port);
        }
    }

    /**
     * Resets the registry and ensures the contract tap exists before every interaction.
     * This provides a clean baseline for the tests.
     */
    @BeforeEach
    void resetAndSeedRegistry() {
        tapRegistry.clear();
        tapRegistry.save(new Tap(CONTRACT_TAP_ID, CONTRACT_FLOW_VOLUME));
        log.info("✅ Registry reset and seeded with contract tap. Current Taps: {}",
                tapRegistry.findAll().stream().map(Tap::id).toList());
    }

    // ========================================================================
    // PACT STATE HANDLERS – exact names from the contract
    // ========================================================================

    /**
     * State: {@code "there are existing dispensers"}.
     * The registry already contains the contract tap from {@link #resetAndSeedRegistry()}.
     */
    @State("there are existing dispensers")
    public void thereAreExistingDispensers() {
        log.info("⚙️ Provider State: 'there are existing dispensers'");
        assertThat(tapRegistry.exists(CONTRACT_TAP_ID)).isTrue();
    }

    /**
     * State: {@code "a tap has usage history"}.
     * Creates an open and close event for the contract tap.
     */
    @State("a tap has usage history")
    public void tapHasUsageHistory() throws InterruptedException {
        log.info("⚙️ Provider State: 'a tap has usage history'");

        // Ensure the tap exists (it does from @BeforeEach)
        assertThat(tapRegistry.exists(CONTRACT_TAP_ID)).isTrue();

        // Create history: open, wait, close
        Instant openTime = Instant.now().minusSeconds(300);
        ingressUseCase.registerTapState(new TapEventCommand(
                UUID.randomUUID().toString(), CONTRACT_TAP_ID, "open", openTime));

        Thread.sleep(200);

        Instant closeTime = Instant.now();
        ingressUseCase.registerTapState(new TapEventCommand(
                UUID.randomUUID().toString(), CONTRACT_TAP_ID, "close", closeTime));

        log.info("✅ Usage history created for tap: {}", CONTRACT_TAP_ID);
    }

    /**
     * State: {@code "no existing dispensers"}.
     * Clears the registry completely.
     */
    @State("no existing dispensers")
    public void noExistingDispensers() {
        tapRegistry.clear();
        log.info("⚙️ Provider State: 'no existing dispensers' – registry cleared.");
    }

    /**
     * State: {@code "a tap is closed"}.
     * The tap exists (from @BeforeEach) and is closed (no open events).
     */
    @State("a tap is closed")
    public void tapIsClosed() {
        log.info("⚙️ Provider State: 'a tap is closed'");
        assertThat(tapRegistry.exists(CONTRACT_TAP_ID)).isTrue();
        // Ensure no open events – closed by default
    }

    // ========================================================================
    // Verification
    // ========================================================================

    /**
     * The core JUnit 5 Test Template that Pact uses to generate an individual test
     * for every interaction defined in the consumer-driven contract.
     */
    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void pactVerificationTestTemplate(PactVerificationContext context) {
        if (context != null) {
            context.verifyInteraction();
        }
    }
}