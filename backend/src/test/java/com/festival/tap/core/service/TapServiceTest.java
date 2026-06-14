package com.festival.tap.core.service;

import com.festival.tap.core.domain.Tap;
import com.festival.tap.core.port.in.command.CreateTapCommand;
import com.festival.tap.core.port.out.TapRegistryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * <h1>Unit Tests for TapCreationService (combined creation and listing)</h1>
 *
 * <p>Verifies that {@link TapService} correctly creates taps,
 * generates valid UUIDs, delegates to the registry, and retrieves all
 * registered configurations.</p>
 *
 * <h2>Hexagonal Layer Under Test</h2>
 * <p><b>Application Service</b> – Implements both
 * {@link com.festival.tap.core.port.in.TapCreationUseCase} and
 * {@link com.festival.tap.core.port.in.TapListUseCase}.</p>
 *
 * <h2>Design – Isolated Unit Tests</h2>
 * <p>The service is instantiated with a mock {@link TapRegistryPort}.
 * No Spring context is started.</p>
 *
 * <h2>Test Environment</h2>
 * <p>JUnit 5 + Mockito. Pure unit tests.</p>
 *
 * <h2>Business Risks if these Tests Fail</h2>
 * <ul>
 *   <li><b>P0 – Duplicate or invalid IDs:</b> Creation must generate proper UUIDs.</li>
 *   <li><b>P0 – Missing persistence call:</b> Tap must be saved to registry.</li>
 *   <li><b>P1 – Null command handling:</b> Clear exception prevents silent failures.</li>
 *   <li><b>P1 – Missing listing:</b> Registry call must be forwarded correctly.</li>
 * </ul>
 *
 * <h2>Test Method Summary</h2>
 * <ul>
 *   <li>{@link #shouldCreateTapWithValidCommand()} – Creation happy path.</li>
 *   <li>{@link #shouldThrowExceptionWhenCommandIsNull()} – Null guard.</li>
 *   <li>{@link #shouldGenerateValidUuid()} – UUID format validation.</li>
 *   <li>{@link #shouldReturnAllTapsFromRegistry()} – Listing delegates correctly.</li>
 *   <li>{@link #shouldReturnEmptyListWhenNoTaps()} – Empty list case.</li>
 * </ul>
 *
 * @see TapService
 * @see TapRegistryPort
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TapCreationService Unit Tests")
class TapServiceTest {

    @Mock
    private TapRegistryPort tapRegistry;

    private TapService service;

    @BeforeEach
    void setUp() {
        service = new TapService(tapRegistry);
    }

    // ========================= CREATION TESTS =========================

    @Test
    @DisplayName("Should create tap with valid command and save to registry")
    void shouldCreateTapWithValidCommand() {
        double flowVolume = 0.064;
        CreateTapCommand command = new CreateTapCommand(flowVolume);

        Tap result = service.create(command);

        assertThat(result).isNotNull();
        assertThat(result.id()).isNotNull().isNotBlank();
        assertThat(result.flowVolume()).isEqualTo(flowVolume);

        ArgumentCaptor<Tap> tapCaptor = ArgumentCaptor.forClass(Tap.class);
        verify(tapRegistry).save(tapCaptor.capture());

        Tap savedTap = tapCaptor.getValue();
        assertThat(savedTap.id()).isEqualTo(result.id());
        assertThat(savedTap.flowVolume()).isEqualTo(flowVolume);
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when command is null")
    void shouldThrowExceptionWhenCommandIsNull() {
        assertThatThrownBy(() -> service.create(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CreateTapCommand must not be null");

        verifyNoInteractions(tapRegistry);
    }

    @Test
    @DisplayName("Should generate a valid UUID as tap identifier")
    void shouldGenerateValidUuid() {
        CreateTapCommand command = new CreateTapCommand(0.064);
        Tap result = service.create(command);
        assertThat(UUID.fromString(result.id())).isNotNull();
    }

    // ========================= LISTING TESTS =========================

    @Test
    @DisplayName("Should return all taps from registry")
    void shouldReturnAllTapsFromRegistry() {
        Tap tap1 = new Tap("id1", 0.064);
        Tap tap2 = new Tap("id2", 0.128);
        List<Tap> expected = List.of(tap1, tap2);
        when(tapRegistry.findAll()).thenReturn(expected);

        List<Tap> result = service.findAll();

        assertThat(result).isSameAs(expected);
        verify(tapRegistry).findAll();
    }

    @Test
    @DisplayName("Should return empty list when no taps exist")
    void shouldReturnEmptyListWhenNoTaps() {
        when(tapRegistry.findAll()).thenReturn(List.of());

        List<Tap> result = service.findAll();

        assertThat(result).isEmpty();
        verify(tapRegistry).findAll();
    }
}