package com.festival.tap.core.port.in;

import com.festival.tap.core.domain.Tap;
import java.util.List;

/**
 * <h1>Tap List Use Case (Inbound Port)</h1>
 *
 * <p>This use case retrieves all registered tap configurations from the system.
 * It provides a read‑only view of the static dispenser assets (IDs and flow volumes).
 * The operational state (open/close) is not included; it can be obtained separately
 * by reducing the event stream per tap or by using a dedicated projection.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Inbound (Driving) Port</b> – Exposes a query to outer adapters
 * (e.g., REST controller) to list all taps. The adapter calls this method
 * to populate administrative dashboards or client‑side drop‑down menus.</p>
 *
 * <h2>Behavioural Contract</h2>
 * <ul>
 *   <li>Retrieves all tap configurations stored in the outbound
 *       {@link com.festival.tap.core.port.out.TapRegistryPort}.</li>
 *   <li>Returns an immutable list of {@link Tap} records. The order is
 *       implementation‑defined (typically insertion order or undefined).</li>
 *   <li>If no taps have been created, returns an empty list (never {@code null}).</li>
 *   <li>This method does not interact with the event store; it only reads
 *       static configuration.</li>
 * </ul>
 *
 * <h2>Integration with Other Components</h2>
 * <ul>
 *   <li><b>Outbound port used:</b>
 *       {@link com.festival.tap.core.port.out.TapRegistryPort#findAll()}</li>
 *   <li><b>No event replay</b> – Because the list does not include current status,
 *       it remains simple and fast.</li>
 * </ul>
 *
 * <h2>Business Risk if this Use Case Fails</h2>
 * <ul>
 *   <li><b>P1 – Missing taps:</b> If the registry is empty due to a persistence
 *       failure, the UI will appear empty, confusing administrators.</li>
 *   <li><b>P2 – Performance:</b> If the registry holds thousands of taps and the
 *       implementation retrieves them inefficiently, the endpoint may become slow.</li>
 * </ul>
 *
 * @see Tap
 * @see com.festival.tap.core.port.out.TapRegistryPort
 */
public interface TapListUseCase {

    /**
     * Returns a list of all registered tap configurations.
     *
     * <p>The returned list is immutable; modifications to the underlying registry
     * after the method returns are not reflected in the returned object.
     * The order of taps is not specified.</p>
     *
     * @return a read‑only list of {@link Tap} records, never {@code null}
     *         (empty list if no taps exist)
     */
    List<Tap> findAll();
}