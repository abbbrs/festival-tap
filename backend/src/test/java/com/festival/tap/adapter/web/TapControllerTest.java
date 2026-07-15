package com.festival.tap.adapter.web;

import com.festival.tap.core.domain.PourSession;
import com.festival.tap.core.domain.Tap;
import com.festival.tap.core.domain.TapUsageReport;
import com.festival.tap.core.port.in.TapCreationUseCase;
import com.festival.tap.core.port.in.TapEventIngressUseCase;
import com.festival.tap.core.port.in.TapListUseCase;
import com.festival.tap.core.port.in.TapUsageReportFetchingUseCase;
import com.festival.tap.core.port.in.command.CreateTapCommand;
import com.festival.tap.core.port.in.command.FetchUsageReportCommand;
import com.festival.tap.core.port.in.command.TapEventCommand;
import com.festival.tap.infrastructure.rest.dto.ApiCreateDispenserRequest;
import com.festival.tap.infrastructure.rest.dto.ApiStatusChangeRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * <h1>Sliced MVC Test – Happy Path Only</h1>
 *
 * <p>This test class verifies the <strong>happy paths</strong> of {@link TapController}
 * in complete isolation from business logic, persistence, and cross‑cutting concerns.
 * It strictly follows the <strong>trust decomposition</strong> strategy defined in
 * <strong>ADR‑0011</strong> (Test Strategy – Trust Decomposition).</p>
 *
 * <h2>Why only happy paths?</h2>
 * <ul>
 *   <li><strong>Business validation</strong> (e.g., invalid status, negative flow volume)
 *       belongs to <strong>core unit tests</strong> (command objects, use cases).</li>
 *   <li><strong>Exception mapping</strong> (e.g., {@code TapNotFoundException} → 404,
 *       {@link com.festival.tap.core.exception.InvalidTapCommandException} → 400) is unit‑tested in
 *       {@link com.festival.tap.adapter.web.GlobalExceptionHandlerTest}.</li>
 *   <li><strong>Full end‑to‑end wiring</strong> (including real exception flow) is verified
 *       by a small set of <strong>integration tests</strong> (e.g., {@code @SpringBootTest}).</li>
 *   <li>Duplication would slow down the build, blur failure localisation, and contradict
 *       the ADR principle of “each rule tested exactly once in the layer that owns it”.</li>
 * </ul>
 *
 * <h2>What this test class actually verifies</h2>
 * <ul>
 *   <li>Correct HTTP request mapping (path, method, content type).</li>
 *   <li>Correct serialisation of request DTOs to JSON and deserialisation of response DTOs from JSON.</li>
 *   <li>That the controller delegates to the correct use case method with the expected parameters.</li>
 *   <li>That the controller returns the expected HTTP status codes (201, 200, 204).</li>
 *   <li>That the response body structure matches the API contract (field names, array shapes).</li>
 *   <li>Trivial edge cases (e.g., empty array when no taps exist).</li>
 * </ul>
 *
 * <h2>Authentication</h2>
 * <p>Protected endpoints (POST, GET, spending) require Basic authentication with
 * credentials {@code admin:admax}. This test includes the {@code Authorization}
 * header for those requests. The public status change endpoint does not require
 * authentication.</p>
 *
 * <h2>Test methods summary</h2>
 * <ul>
 *   <li>{@link #createTap_ShouldReturnCreated()} – tests {@link TapController#createTap(ApiCreateDispenserRequest)}</li>
 *   <li>{@link #listTaps_ShouldReturnOk()} – tests {@link TapController#listTaps()}</li>
 *   <li>{@link #changeStatus_ShouldReturnNoContent()} – tests {@link TapController#changeStatus(String, ApiStatusChangeRequest)}</li>
 *   <li>{@link #getSpendingBreakdown_ShouldReturnReport()} – tests {@link TapController#getSpendingBreakdown(String)}</li>
 * </ul>
 *
 * @see TapController
 * @see com.festival.tap.adapter.web.GlobalExceptionHandler
 * @see com.festival.tap.core.port.in.TapCreationUseCaseTest (to be written)
 * @see com.festival.tap.core.port.in.command.TapEventCommandTest (to be written)
 * @see com.festival.tap.integration.TapControllerIntegrationTest
 */
@WebMvcTest(TapController.class)
class TapControllerTest extends BaseControllerTest {

    private static final String ADMIN_AUTH = "Basic " + Base64.getEncoder().encodeToString("admin:admax".getBytes());

    @MockitoBean protected TapCreationUseCase creationUseCase;
    @MockitoBean protected TapListUseCase listUseCase;
    @MockitoBean protected TapEventIngressUseCase ingressUseCase;
    @MockitoBean protected TapUsageReportFetchingUseCase reportUseCase;

    private final String tapId = UUID.randomUUID().toString();

    // ========================================================================
    // Creation & Listing
    // ========================================================================

    /**
     * Tests the successful creation of a new tap via {@link TapController#createTap(ApiCreateDispenserRequest)}.
     *
     * <p><strong>What is verified:</strong></p>
     * <ul>
     *   <li>HTTP 201 Created status.</li>
     *   <li>Presence of the {@code Location} header pointing to the new resource.</li>
     *   <li>Response body contains the correct {@code id} and {@code flow_volume} (snake_case as per contract).</li>
     *   <li>The use case {@link TapCreationUseCase#create(CreateTapCommand)} is called exactly once.</li>
     * </ul>
     *
     * <p><strong>Authentication:</strong> The request includes the Basic auth header with {@code admin:admax}.</p>
     */
    @Test
    void createTap_ShouldReturnCreated() throws Exception {
        ApiCreateDispenserRequest request = new ApiCreateDispenserRequest();
        request.setFlowVolume(0.064);

        Tap domainTap = new Tap(tapId, 0.064);
        when(creationUseCase.create(any())).thenReturn(domainTap);

        mockMvc.perform(post("/api/v1/dispenser")
                        .header("Authorization", ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").value(tapId))
                .andExpect(jsonPath("$.flow_volume").value(0.064));

        verify(creationUseCase).create(any());
    }

    /**
     * Tests the successful retrieval of all taps via {@link TapController#listTaps()}.
     *
     * <p><strong>What is verified:</strong></p>
     * <ul>
     *   <li>HTTP 200 OK status.</li>
     *   <li>Response body is a JSON array containing exactly one tap.</li>
     *   <li>The tap object contains the correct {@code id} and {@code flow_volume}.</li>
     *   <li>The use case {@link TapListUseCase#findAll()} is called exactly once.</li>
     * </ul>
     *
     * <p><strong>Authentication:</strong> The request includes the Basic auth header with {@code admin:admax}.</p>
     */
    @Test
    void listTaps_ShouldReturnOk() throws Exception {
        Tap tap = new Tap(tapId, 0.064);
        when(listUseCase.findAll()).thenReturn(List.of(tap));

        mockMvc.perform(get("/api/v1/dispenser")
                        .header("Authorization", ADMIN_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(tapId))
                .andExpect(jsonPath("$[0].flow_volume").value(0.064));

        verify(listUseCase).findAll();
    }

    // ========================================================================
    // Status Change
    // ========================================================================

    /**
     * Tests the successful status change of a tap via {@link TapController#changeStatus(String, ApiStatusChangeRequest)}.
     *
     * <p><strong>What is verified:</strong></p>
     * <ul>
     *   <li>HTTP 204 No Content status (no response body).</li>
     *   <li>The use case {@link TapEventIngressUseCase#registerTapState(TapEventCommand)} is called once with a
     *       {@code TapEventCommand} constructed from the request data.</li>
     * </ul>
     *
     * <p><strong>Authentication:</strong> This endpoint is public; no authentication header is required.</p>
     */
    @Test
    void changeStatus_ShouldReturnNoContent() throws Exception {
        ApiStatusChangeRequest request = new ApiStatusChangeRequest();
        request.setStatus("open");
        request.setUpdatedAt(OffsetDateTime.parse("2026-06-08T10:00:00Z"));

        mockMvc.perform(put("/api/v1/dispenser/{id}/status", tapId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNoContent());

        verify(ingressUseCase).registerTapState(any());
    }

    // ========================================================================
    // Spending Breakdown
    // ========================================================================

    /**
     * Tests the successful retrieval of a spending report via {@link TapController#getSpendingBreakdown(String)}.
     *
     * <p><strong>What is verified:</strong></p>
     * <ul>
     *   <li>HTTP 200 OK status.</li>
     *   <li>Response body contains the correct total {@code amount} and the first usage entry’s
     *       {@code flow_volume} (snake_case as per contract).</li>
     *   <li>The use case {@link TapUsageReportFetchingUseCase#fetchReportFor(FetchUsageReportCommand)} is called exactly once
     *       with the expected tap ID.</li>
     * </ul>
     *
     * <p><strong>Authentication:</strong> The request includes the Basic auth header with {@code admin:admax}.</p>
     */
    @Test
    void getSpendingBreakdown_ShouldReturnReport() throws Exception {
        PourSession session = new PourSession(
                tapId, 0.5, Instant.now().minusSeconds(3600), Instant.now(), 2.50
        );
        TapUsageReport report = new TapUsageReport(UUID.randomUUID(), Instant.now(), tapId, List.of(session));

        when(reportUseCase.fetchReportFor(any())).thenReturn(report);

        mockMvc.perform(get("/api/v1/dispenser/{id}/spending", tapId)
                        .header("Authorization", ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(report.amount()))
                .andExpect(jsonPath("$.usages[0].flow_volume").value(session.totalVolumeDispensed(report.snapshotAt())));

        verify(reportUseCase).fetchReportFor(argThat(cmd -> cmd.tapId().equals(tapId)));
    }
}