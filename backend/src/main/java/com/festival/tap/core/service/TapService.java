package com.festival.tap.core.service;

import com.festival.tap.core.domain.Tap;
import com.festival.tap.core.port.in.TapCreationUseCase;
import com.festival.tap.core.port.in.TapListUseCase;
import com.festival.tap.core.port.in.command.CreateTapCommand;
import com.festival.tap.core.port.out.TapRegistryPort;

import java.util.List;
import java.util.UUID;

/**
 * <h1>Tap Service – Application Layer</h1>
 *
 * <p>This service implements both {@link TapCreationUseCase} and
 * {@link TapListUseCase} inbound ports. It handles the creation of new
 * tap dispensers and the retrieval of all registered taps.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Application Service</b> – Orchestrates write and read operations
 * using the outbound {@link TapRegistryPort}. No business logic beyond
 * ID generation and delegation.</p>
 *
 * <h2>Behaviour</h2>
 * <ul>
 *   <li><b>Create:</b> Accepts a validated {@link CreateTapCommand},
 *       generates a UUID, creates an immutable {@link Tap}, and persists
 *       it via the registry.</li>
 *   <li><b>List:</b> Returns all taps from the registry (empty list if
 *       none).</li>
 * </ul>
 *
 * @see TapCreationUseCase
 * @see TapListUseCase
 * @see TapRegistryPort
 */
public class TapService implements TapCreationUseCase, TapListUseCase {

    private final TapRegistryPort tapRegistry;

    public TapService(TapRegistryPort tapRegistry) {
        this.tapRegistry = tapRegistry;
    }

    @Override
    public Tap create(CreateTapCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("CreateTapCommand must not be null");
        }
        String id = UUID.randomUUID().toString();
        Tap tap = new Tap(id, command.flowVolume());
        tapRegistry.save(tap);
        return tap;
    }

    @Override
    public List<Tap> findAll() {
        return tapRegistry.findAll();
    }
}