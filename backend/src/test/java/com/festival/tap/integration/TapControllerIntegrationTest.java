package com.festival.tap.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.festival.tap.adapter.persistence.memory.InMemoryTapEventStore;
import com.festival.tap.adapter.persistence.memory.InMemoryTapRegistry;
import com.festival.tap.core.port.out.TimeProviderPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.Base64;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * <h1>Integration Tests for TapController (Full Stack, Stage‑1)</h1>
 *
 * <p>Verifies end‑to‑end behaviour of the tap management API using the real
 * application context with in‑memory event store and registry. All JPA and
 * DataSource auto‑configurations are disabled because Stage‑1 does not require
 * a database.</p>
 *
 * <h2>Test Environment</h2>
 * <ul>
 *   <li>Spring Boot test with random port and {@link MockMvc}.</li>
 *   <li>Active profile {@code stage-1} to enable in‑memory implementations.</li>
 *   <li>Fixed {@link TimeProviderPort} to make open session calculations deterministic.</li>
 *   <li>Basic authentication with fixed credentials {@code admin:admax} for protected endpoints.</li>
 * </ul>
 *
 * <h2>Authentication</h2>
 * <p>Protected endpoints (POST /dispenser, GET /dispenser, GET /dispenser/{id}/spending)
 * require Basic authentication. The public status change endpoint (PUT /dispenser/{id}/status)
 * is accessible without authentication. All protected requests in this test include
 * the {@code Authorization} header.</p>
 *
 * <h2>What is tested</h2>
 * <ul>
 *   <li>Creation of a tap and listing all taps.</li>
 *   <li>Opening and closing a tap, then retrieving a spending report with calculated amounts.</li>
 *   <li>Conflict detection (duplicate open, duplicate close).</li>
 *   <li>404 Not Found for non‑existent taps.</li>
 *   <li>400 Bad Request for invalid status values.</li>
 * </ul>
 *
 * @see com.festival.tap.adapter.web.TapController
 * @see com.festival.tap.adapter.web.BasicAuthFilter
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("stage-1")
@TestPropertySource(properties = {
        "spring.autoconfigure.exclude=" +
                "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration," +
                "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration," +
                "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration",
        "spring.data.jpa.repositories.enabled=false",
        "spring.jpa.hibernate.ddl-auto=none"
})
@DisplayName("TapController Integration Tests")
class TapControllerIntegrationTest {

    private static final String ADMIN_AUTH = "Basic " + Base64.getEncoder().encodeToString("admin:admax".getBytes());

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryTapRegistry tapRegistry;

    @Autowired
    private InMemoryTapEventStore eventStore;

    private String createdTapId;

    @TestConfiguration
    static class TestConfig {

        /**
         * Provides an ObjectMapper configured for Java 8 date/time types.
         *
         * @return the ObjectMapper bean
         */
        @Bean
        @Primary
        public ObjectMapper objectMapper() {
            return new ObjectMapper()
                    .registerModule(new JavaTimeModule())
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        }

        /**
         * Provides a fixed TimeProviderPort that always returns the same instant,
         * making the spending report deterministic.
         *
         * @return the fixed time provider
         */
        @Bean
        @Primary
        public TimeProviderPort fixedTimeProvider() {
            return new TimeProviderPort() {
                @Override
                public Instant now() {
                    return Instant.parse("2026-06-08T12:00:00Z");
                }
            };
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        // Clear in‑memory stores to ensure a clean state for each test
        tapRegistry.clear();
        eventStore.clear();

        String createJson = """
                {"flow_volume": 0.064}
                """;
        MvcResult result = mockMvc.perform(post("/api/v1/dispenser")
                        .header("Authorization", ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andReturn();

        String response = result.getResponse().getContentAsString();
        createdTapId = objectMapper.readTree(response).get("id").asText();
    }

    @Test
    @DisplayName("POST /dispenser – create tap, then GET /dispenser lists it")
    void createTapAndList() throws Exception {
        mockMvc.perform(get("/api/v1/dispenser")
                        .header("Authorization", ADMIN_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(createdTapId))
                .andExpect(jsonPath("$[0].flow_volume").value(0.064));
    }

    @Test
    @DisplayName("Open tap → close tap → spending report shows correct amounts")
    void openCloseAndSpending() throws Exception {
        String openJson = """
                {"status": "open", "updated_at": "2026-06-08T11:55:00Z"}
                """;
        mockMvc.perform(put("/api/v1/dispenser/{id}/status", createdTapId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(openJson))
                .andExpect(status().isNoContent());

        String closeJson = """
                {"status": "close", "updated_at": "2026-06-08T11:57:00Z"}
                """;
        mockMvc.perform(put("/api/v1/dispenser/{id}/status", createdTapId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(closeJson))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/dispenser/{id}/spending", createdTapId)
                        .header("Authorization", ADMIN_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(94.08))
                .andExpect(jsonPath("$.usages", hasSize(1)))
                .andExpect(jsonPath("$.usages[0].flow_volume").value(7.68))
                .andExpect(jsonPath("$.usages[0].total_spent").value(94.08))
                .andExpect(jsonPath("$.usages[0].opened_at").value("2026-06-08T11:55:00Z"))
                .andExpect(jsonPath("$.usages[0].closed_at").value("2026-06-08T11:57:00Z"));
    }

    @Test
    @DisplayName("Open tap → open again → conflict 409")
    void duplicateOpenReturnsConflict() throws Exception {
        String openJson = """
                {"status": "open", "updated_at": "2026-06-08T11:55:00Z"}
                """;
        mockMvc.perform(put("/api/v1/dispenser/{id}/status", createdTapId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(openJson))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/v1/dispenser/{id}/status", createdTapId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(openJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("TAP_ALREADY_OPEN"))
                .andExpect(jsonPath("$.detail").value("Tap already open: " + createdTapId));
    }

    @Test
    @DisplayName("Close tap without opening → conflict 409 (tap already closed)")
    void closeWithoutOpenReturnsConflict() throws Exception {
        String closeJson = """
                {"status": "close", "updated_at": "2026-06-08T11:55:00Z"}
                """;
        mockMvc.perform(put("/api/v1/dispenser/{id}/status", createdTapId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(closeJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("TAP_ALREADY_CLOSED"));
    }

    @Test
    @DisplayName("GET /spending with non‑existent tap → 404 Not Found")
    void spendingForNonExistentTap() throws Exception {
        String fakeId = "00000000-0000-0000-0000-000000000000";
        mockMvc.perform(get("/api/v1/dispenser/{id}/spending", fakeId)
                        .header("Authorization", ADMIN_AUTH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("TAP_NOT_FOUND"));
    }

    @Test
    @DisplayName("PUT /status with invalid status → 400 Bad Request")
    void invalidStatusReturnsBadRequest() throws Exception {
        String invalidJson = """
                {"status": "half-open", "updated_at": "2026-06-08T11:55:00Z"}
                """;
        mockMvc.perform(put("/api/v1/dispenser/{id}/status", createdTapId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TAP_COMMAND"));
    }
}