package com.festival.tap.adapter.web;

import com.festival.tap.core.port.in.TapCreationUseCase;
import com.festival.tap.core.port.in.TapEventIngressUseCase;
import com.festival.tap.core.port.in.TapListUseCase;
import com.festival.tap.core.port.in.TapUsageReportFetchingUseCase;
import com.festival.tap.core.port.in.command.CreateTapCommand;
import com.festival.tap.core.port.in.command.FetchUsageReportCommand;
import com.festival.tap.core.port.in.command.TapEventCommand;
import com.festival.tap.infrastructure.rest.dto.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * REST Controller for managing beer tap lifecycle and usage reporting.
 *
 * <p>This controller acts as the primary web adapter, mediating between HTTP requests
 * and the core domain use cases. It ensures compliance with RFC 9110 for state changes
 * and resource representation.</p>
 *
 * <h3>Operations:</h3>
 * <ul>
 * <li>{@link #createTap(ApiCreateDispenserRequest)} - Initializes a new tap asset.</li>
 * <li>{@link #listTaps()} - Retrieves an inventory of all active taps.</li>
 * <li>{@link #changeStatus(String, ApiStatusChangeRequest)} - Modifies the tap's operational state.</li>
 * <li>{@link #getSpendingBreakdown(String)} - Calculates financial usage statistics for a specific tap.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/dispenser")
public class TapController {

    private final TapCreationUseCase creationUseCase;
    private final TapListUseCase listUseCase;
    private final TapEventIngressUseCase ingressUseCase;
    private final TapUsageReportFetchingUseCase reportUseCase;

    public TapController(
            TapCreationUseCase creationUseCase,
            TapListUseCase listUseCase,
            TapEventIngressUseCase ingressUseCase,
            TapUsageReportFetchingUseCase reportUseCase) {
        this.creationUseCase = creationUseCase;
        this.listUseCase = listUseCase;
        this.ingressUseCase = ingressUseCase;
        this.reportUseCase = reportUseCase;
    }

    /**
     * Registers a new tap asset in the system.
     *
     * <p><b>Request Example:</b><pre>{ "flow_volume": 0.064 }</pre></p>
     * <p><b>Response Example (201 Created):</b><pre>{ "id": "uuid-...", "flow_volume": 0.064 }</pre></p>
     *
     * @param request The configuration for the new tap.
     * @return 201 Created with the location header.
     */
    @PostMapping
    public ResponseEntity<ApiDispenser> createTap(@RequestBody ApiCreateDispenserRequest request) {
        var domainTap = creationUseCase.create(new CreateTapCommand(request.getFlowVolume()));

        var responseBody = new ApiDispenser();
        responseBody.setId(domainTap.id());
        responseBody.setFlowVolume(domainTap.flowVolume());

        var location = URI.create("/dispenser/" + domainTap.id());
        return ResponseEntity.created(location).body(responseBody);
    }

    /**
     * Lists all registered tap assets.
     *
     * <p><b>Response Example (200 OK):</b><pre>[ { "id": "...", "flow_volume": 0.064 } ]</pre></p>
     *
     * @return List of all current dispensers.
     */
    @GetMapping
    public ResponseEntity<List<ApiDispenser>> listTaps() {
        List<ApiDispenser> response = listUseCase.findAll().stream()
                .map(tap -> {
                    ApiDispenser dto = new ApiDispenser();
                    dto.setId(tap.id());
                    dto.setFlowVolume(tap.flowVolume());
                    return dto;
                })
                .toList();
        return ResponseEntity.ok(response);
    }

    /**
     * Synchronously changes the operational status of a tap.
     * The system processes the provided status and timestamp directly from the request.
     *
     * <p><b>Request Example:</b><pre>{
     * "status": "open",
     * "updated_at": "2022-01-01T02:00:00Z"
     * }</pre></p>
     * <p><b>Responses:</b></p>
     * <ul>
     * <li>204 No Content: Success.</li>
     * <li>400 Bad Request: Invalid status or missing body.</li>
     * <li>404 Not Found: Dispenser ID does not exist.</li>
     * <li>409 Conflict: Dispenser already in the requested state.</li>
     * </ul>
     *
     * @param tapId The UUID of the target tap.
     * @param request The status and timestamp for the transition.
     * @return 204 No Content.
     */
    @PutMapping("/{id}/status")
    public ResponseEntity<Void> changeStatus(
            @PathVariable("id") String tapId,
            @RequestBody ApiStatusChangeRequest request) {

        final var timestamp = request.getUpdatedAt().toInstant();
        final var ingressCommand = new TapEventCommand(
                UUID.randomUUID().toString(),
                tapId,
                request.getStatus(),  // pass raw status, do NOT normalize
                timestamp
        );
        ingressUseCase.registerTapState(ingressCommand);
        return ResponseEntity.noContent().build();
    }

    /**
     * Retrieves aggregated financial and usage data for a specific tap.
     *
     * <p><b>Response Example (200 OK):</b><pre>
     * {
     * "amount": 57.678,
     * "usages": [
     * { "opened_at": "2026-06-06T10:00:00Z", "closed_at": "2026-06-06T10:00:50Z", "flow_volume": 0.064, "total_spent": 39.2 }
     * ]
     * }</pre></p>
     *
     * @param tapId The UUID of the tap to query.
     * @return 200 OK with report details.
     */
    @GetMapping("/{id}/spending")
    public ResponseEntity<ApiSpendingResponse> getSpendingBreakdown(@PathVariable("id") String tapId) {
        final var command = new FetchUsageReportCommand(tapId);
        final var report = reportUseCase.fetchReportFor(command);
        final var snapshot = report.snapshotAt();
        final var usageLines = report.pourSessionList().stream()
                .map(session -> {
                    ApiUsageLine lineDto = new ApiUsageLine();
                    lineDto.setOpenedAt(session.openedAt().atOffset(ZoneOffset.UTC));
                    lineDto.setClosedAt(session.closedAt() != null ? session.closedAt().atOffset(ZoneOffset.UTC) : null);
                    lineDto.setFlowVolume(session.totalVolumeDispensed(snapshot));
                    lineDto.setTotalSpent(session.totalSpent(snapshot));
                    return lineDto;
                })
                .toList();

        ApiSpendingResponse response = new ApiSpendingResponse();
        response.setAmount(report.amount());
        response.setUsages(usageLines);
        return ResponseEntity.ok(response);
    }
}