package com.festival.tap.adapter.persistence.memory;

import com.festival.tap.core.domain.Tap;
import com.festival.tap.core.port.out.TapRegistryPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * <h1>In‑Memory Tap Registry (Stage‑1)</h1>
 *
 * <p>Implements {@link TapRegistryPort} using a thread‑safe {@link ConcurrentHashMap}.
 * All data is stored in JVM memory and lost when the application stops. This
 * implementation is activated only with the {@code stage-1} profile.</p>
 */
@Component
@Profile("stage-1")
public class InMemoryTapRegistry implements TapRegistryPort {

    private final Map<String, Tap> storage = new ConcurrentHashMap<>();

    @Override
    public void save(Tap tap) {
        storage.put(tap.id(), tap);
    }

    @Override
    public Optional<Tap> findById(String id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<Tap> findAll() {
        return List.copyOf(storage.values());
    }

    @Override
    public boolean exists(String id) {
        return storage.containsKey(id);
    }

    public void clear() {
        storage.clear();
    }
}