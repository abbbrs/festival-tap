package com.festival.tap.core.port.in;

import com.festival.tap.core.domain.Tap;
import com.festival.tap.core.port.in.command.CreateTapCommand;
import com.festival.tap.core.exception.InvalidTapCommandException;

/**
 * <h1>Tap Creation Use Case (Inbound Port)</h1>
 *
 * <p>This use case handles the creation of a new tap dispenser asset.
 * The tap is a physical device with a fixed flow volume (litres per second)
 * that never changes over its lifetime. Creation does not generate a
 * {@link com.festival.tap.core.domain.TapEvent} because no operational
 * transition occurs; the tap is simply registered in the configuration
 * registry.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Inbound (Driving) Port</b> – Exposes a use case to the outer
 * adapters (e.g., REST controller) to create a tap asset. The adapter
 * creates a {@link CreateTapCommand} from the request and invokes this method.</p>
 *
 * <h2>Behavioural Contract</h2>
 * <ul>
 *   <li>Accepts a validated {@link CreateTapCommand} (the command ensures
 *       {@code flowVolume} is positive).</li>
 *   <li>Generates a unique identifier for the tap (UUID).</li>
 *   <li>Persists the tap configuration in the outbound registry
 *       (e.g., in‑memory map or database table).</li>
 *   <li>Returns the immutable {@link Tap} record containing the assigned
 *       ID and the flow volume.</li>
 *   <li>If the command is invalid (should never happen because validation
 *       happens at command construction), the use case does not need to
 *       perform additional validation.</li>
 *   <li>If a tap with the same ID already exists (duplicate creation),
 *       the behaviour is implementation‑defined; typically, a new tap
 *       with a new ID is always created because IDs are randomly generated.</li>
 * </ul>
 *
 * <h2>Integration with the Event Store</h2>
 * <p>This use case does <b>not</b> interact with the event store. The
 * operational state of the tap (open/close) is captured separately via
 * {@link TapEventIngressUseCase}. The configuration registry is independent
 * of the event log, ensuring that a tap can exist without having performed
 * any action.</p>
 *
 * <h2>Business Risk if this Use Case Fails</h2>
 * <ul>
 *   <li><b>P0 – Duplicate IDs:</b> If the ID generation is not collision‑free,
 *       two dispensers could share the same identifier, leading to state
 *       corruption.</li>
 *   <li><b>P0 – Unpersisted configuration:</b> If the registry fails to store
 *       the tap, subsequent commands (open/close) will treat the tap as
 *       non‑existent (404).</li>
 *   <li><b>P1 – Invalid flow volume:</b> Validation in the command object
 *       prevents non‑positive flow volumes from ever reaching this use case.</li>
 * </ul>
 *
 * @see CreateTapCommand
 * @see Tap
 * @see TapEventIngressUseCase
 * @see com.festival.tap.core.port.out.TapRegistryPort
 */
public interface TapCreationUseCase {

    /**
     * Creates a new tap dispenser from the given command.
     *
     * <p>The implementation must generate a unique, non‑null identifier
     * (e.g., {@link java.util.UUID#randomUUID()}) and store the tap
     * configuration in an outbound registry. The returned {@link Tap}
     * record is immutable and contains the generated ID and the flow volume
     * from the command.</p>
     *
     * @param command the validated command containing the flow volume
     * @return an immutable {@link Tap} record representing the newly
     *         created dispenser, with a unique ID and the given flow volume
     * @throws InvalidTapCommandException if the command is {@code null}
     *         (should not happen when properly used)
     */
    Tap create(CreateTapCommand command);
}