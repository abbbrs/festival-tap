package com.festival.tap.adapter.persistence.memory;

import com.festival.tap.core.port.out.PricingPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * <h1>In‑Memory Pricing Port – Stage‑1 Implementation</h1>
 *
 * <p>This component provides the beer price per litre for the Stage‑1 (in‑memory)
 * deployment. It implements {@link PricingPort} and relies on the interface’s
 * default method, which returns the fixed price of {@code 12.25} €/L.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Infrastructure Adapter (Outbound)</b> – It resides in the
 * {@code adapter.persistence.memory} package and fulfills the outbound port
 * contract defined in the core. The adapter is activated only when the Spring
 * profile {@code stage-1} is active.</p>
 *
 * <h2>Behaviour</h2>
 * <ul>
 *   <li>The price is hard‑coded to {@code 12.25} €/L, which matches the MVP
 *       specification.</li>
 *   <li>No external configuration or database is required.</li>
 * </ul>
 *
 * <h2>Limitations (Stage‑1 Only)</h2>
 * <ul>
 *   <li>The price cannot be changed without code modification.</li>
 *   <li>Not suitable for multi‑tenant or dynamic pricing environments.</li>
 * </ul>
 *
 * <h2>Business Risk if this Adapter is Used in Production</h2>
 * <ul>
 *   <li><b>P1 – Wrong price:</b> If the fixed price does not reflect actual
 *       beer cost, financial reports will be incorrect.</li>
 *   <li><b>P2 – No dynamic adjustment:</b> Price changes require redeployment.</li>
 * </ul>
 *
 * @see PricingPort
 */
@Component
@Profile("stage-1")
public class InMemoryPricingPort implements PricingPort {
    // No override – uses the default method from PricingPort (returns 12.25)
}
