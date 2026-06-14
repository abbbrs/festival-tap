package com.festival.tap.architecture;

import com.festival.testsupport.architecture.HexagonalArchitectureRules;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * <h1>Hexagonal Architecture Tests – Backend Module</h1>
 *
 * <p>This test class is the mechanical gate that prevents architectural drift
 * in the {@code tap-backend} module. Every test corresponds to one rule defined
 * in {@link HexagonalArchitectureRules} and will fail with a descriptive
 * violation report if the codebase breaks the corresponding invariant.</p>
 *
 * <h2>Package Layout Under Test</h2>
 * <pre>
 *  com.festival.tap
 *  ├── TapBackendApplication          (entry point)
 *  ├── config.BackendConfig           (Spring wiring – may import adapters)
 *  ├── core                           (protected hexagon)
 *  │   ├── domain.*                   (Tap, TapEvent, PourSession, TapUsageReport)
 *  │   ├── exception.*                (FestivalException hierarchy)
 *  │   ├── port.in.*                  (TapCreationUseCase, TapListUseCase,
 *  │   │                               TapEventIngressUseCase,
 *  │   │                               TapUsageReportFetchingUseCase)
 *  │   ├── port.in.command.*          (CreateTapCommand, TapEventCommand,
 *  │   │                               FetchUsageReportCommand)
 *  │   ├── port.out.*                 (TapRegistryPort, TapEventPublishingPort,
 *  │   │                               TapEventFetchingPort, PricingPort,
 *  │   │                               TimeProviderPort)
 *  │   └── service.*                  (TapService, TapEventIngressService,
 *  │                                   TapUsageReportService)
 *  └── adapter                        (infrastructure shell)
 *      ├── persistence.memory.*       (Stage-1 in-memory implementations)
 *      └── web.*                      (TapController, GlobalExceptionHandler,
 *                                      BasicAuthFilter)
 * </pre>
 *
 * <h2>Design Decisions</h2>
 * <ul>
 *   <li>{@link TestInstance.Lifecycle#PER_CLASS} — bytecode is imported once
 *       for the entire test class, not once per test method. Scanning classpath
 *       bytecode is expensive; sharing one {@link JavaClasses} instance across
 *       all tests halves the test setup time.</li>
 *   <li>Test classes are excluded via
 *       {@link ImportOption.Predefined#DO_NOT_INCLUDE_TESTS} to avoid false
 *       positives from test helpers that intentionally cross boundaries.</li>
 *   <li>Only {@code com.festival.tap} is imported. {@code com.festival.common}
 *       is a separate module validated by its own architecture test.</li>
 *   <li>All rule invocations are qualified as
 *       {@code HexagonalArchitectureRules.ruleName()} — never via static import.
 *       Static import would create name collisions between test method names and
 *       rule factory method names, causing the test method to call itself
 *       recursively instead of the rule factory.</li>
 * </ul>
 *
 * <h2>When a Test Fails</h2>
 * <ol>
 *   <li>Read the rule Javadoc in {@link HexagonalArchitectureRules} for
 *       specific remediation guidance.</li>
 *   <li>Move the offending class to the correct package, or replace the direct
 *       import with a port interface injection.</li>
 *   <li>If the violation is intentional and justified, document it in an ADR
 *       and annotate the offending class with {@code @ArchIgnore}, referencing
 *       the ADR number in the annotation reason.</li>
 * </ol>
 *
 * <h2>Business Risk if These Tests Are Disabled</h2>
 * <ul>
 *   <li><b>P0 – Architecture decay:</b> Framework annotations and adapter
 *       imports accumulate silently in the core, making Stage-2 (JPA) and
 *       Stage-3 (Kafka) migrations progressively more expensive.</li>
 *   <li><b>P0 – Untestable domain:</b> A Spring-annotated core cannot be
 *       unit-tested without a full application context (10–100× slower).</li>
 *   <li><b>P1 – AI code generation drift:</b> The AI engineering framework
 *       (Manifesto §20) relies on structural uniformity; drift degrades
 *       generated code quality.</li>
 * </ul>
 *
 * @see HexagonalArchitectureRules
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Hexagonal Architecture – Backend Module")
class HexagonalArchitectureTest {

    /**
     * Bytecode snapshot of all production classes in the backend module.
     * Populated once in {@link #importClasses()} before any test runs.
     */
    private JavaClasses classes;

    /**
     * Scans the compiled {@code .class} files on the test classpath once,
     * before any test in this class executes.
     *
     * <p>Maven's standard lifecycle guarantees that {@code compile} runs before
     * {@code test}, so the bytecode is always up to date when this runs.</p>
     */
    @BeforeAll
    void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.festival.tap");
    }

    // =========================================================================
    // Layer isolation
    // =========================================================================

    /**
     * Verifies that no class in {@code core.*} depends on any class in
     * {@code adapter.*} or {@code config.*}.
     *
     * <h4>Test Scenario</h4>
     * <ol>
     *   <li><b>Arrangement</b> – production bytecode of {@code com.festival.tap}.</li>
     *   <li><b>Execution</b> – ArchUnit scans all import statements in core classes.</li>
     *   <li><b>Verification</b> – no import from {@code adapter.*} or {@code config.*}
     *       appears in any class under {@code core.*}.</li>
     * </ol>
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P0</b> – core becomes coupled to Stage-1 in-memory implementations;
     *       Stage-2 JPA migration requires touching tested service code.</li>
     * </ul>
     */
    @Test
    @DisplayName("Core must not depend on adapters or config")
    void rule_coreMustNotDependOnAdapters() {
        HexagonalArchitectureRules.coreMustNotDependOnAdapters().check(classes);
    }

    /**
     * Verifies that application services in {@code core.service.*} do not
     * directly import adapter implementations from {@code adapter.*}.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P0</b> – replacing {@code InMemoryTapRegistry} with a JPA
     *       implementation requires modifying service code
     *       (violates Manifesto §7, Open-Closed).</li>
     * </ul>
     */
    @Test
    @DisplayName("Application services must not depend on adapter implementations")
    void rule_servicesMustNotDependOnAdapters() {
        HexagonalArchitectureRules.servicesMustNotDependOnAdapters().check(classes);
    }

    /**
     * Verifies that no class in {@code core.*} carries Spring stereotype,
     * lifecycle, or JPA persistence annotations.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P1</b> – unit tests must bootstrap a Spring context;
     *       every domain test runs 10–100× slower.</li>
     *   <li><b>P1</b> – {@code @Entity} on domain records couples the domain
     *       to Hibernate and blocks clean Stage-3 evolution.</li>
     * </ul>
     */
    @Test
    @DisplayName("Core must not use Spring or JPA framework annotations")
    void rule_coreMustNotUseFrameworkAnnotations() {
        HexagonalArchitectureRules.coreMustNotUseFrameworkAnnotations().check(classes);
    }

    // =========================================================================
    // Inbound port rules
    // =========================================================================

    /**
     * Verifies that all classes in {@code core.port.in} (excluding command
     * records) are Java interfaces.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P1</b> – concrete inbound ports cannot be mocked in
     *       {@code @WebMvcTest} without Mockito subclass mocking.</li>
     * </ul>
     */
    @Test
    @DisplayName("Inbound ports must be interfaces")
    void rule_inputPortsMustBeInterfaces() {
        HexagonalArchitectureRules.inputPortsMustBeInterfaces().check(classes);
    }

    /**
     * Verifies that all inbound port interfaces (excluding commands) have
     * names ending with {@code UseCase}.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P1</b> – inconsistent naming degrades AI-assisted wiring and
     *       slows human onboarding.</li>
     * </ul>
     */
    @Test
    @DisplayName("Inbound port interfaces must end with 'UseCase'")
    void rule_inputPortsMustBeNamedWithUseCaseSuffix() {
        HexagonalArchitectureRules.inputPortsMustBeNamedWithUseCaseSuffix().check(classes);
    }

    // =========================================================================
    // Outbound port rules
    // =========================================================================

    /**
     * Verifies that all classes in {@code core.port.out} are Java interfaces.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P0</b> – concrete outbound ports prevent adapter swapping
     *       without service constructor changes.</li>
     * </ul>
     */
    @Test
    @DisplayName("Outbound ports must be interfaces")
    void rule_outputPortsMustBeInterfaces() {
        HexagonalArchitectureRules.outputPortsMustBeInterfaces().check(classes);
    }

    /**
     * Verifies that all outbound port interfaces have names ending with
     * {@code Port}.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P1</b> – ArchUnit suffix-targeting rules silently find no
     *       classes and vacuously pass, hiding real violations.</li>
     * </ul>
     */
    @Test
    @DisplayName("Outbound port interfaces must end with 'Port'")
    void rule_outputPortsMustBeNamedWithPortSuffix() {
        HexagonalArchitectureRules.outputPortsMustBeNamedWithPortSuffix().check(classes);
    }

    // =========================================================================
    // Command rules
    // =========================================================================

    /**
     * Verifies that all classes in {@code core.port.in.command} are Java records.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P1</b> – mutable command objects allow callers to modify input
     *       after construction, introducing subtle state bugs.</li>
     * </ul>
     */
    @Test
    @DisplayName("Command objects must be Java records")
    void rule_commandObjectsMustBeRecords() {
        HexagonalArchitectureRules.commandObjectsMustBeRecords().check(classes);
    }

    // =========================================================================
    // Port isolation
    // =========================================================================

    /**
     * Verifies that neither inbound nor outbound ports import any adapter class.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P0</b> – a port referencing an adapter creates a circular
     *       dependency that prevents independent compilation.</li>
     * </ul>
     */
    @Test
    @DisplayName("Ports must not depend on adapter implementations")
    void rule_portsMustNotDependOnAdapters() {
        HexagonalArchitectureRules.portsMustNotDependOnAdapters().check(classes);
    }

    // =========================================================================
    // Adapter placement
    // =========================================================================

    /**
     * Verifies that all {@code @RestController} classes reside in
     * {@code adapter.web}.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P1</b> – controllers in the wrong package bypass security
     *       filter ordering and are not covered by adapter isolation rules.</li>
     * </ul>
     */
    @Test
    @DisplayName("@RestController classes must reside in adapter.web")
    void rule_controllersMustResideInAdapterWeb() {
        HexagonalArchitectureRules.controllersMustResideInAdapterWeb().check(classes);
    }

    /**
     * Verifies that no class in {@code core.*} has a name ending with
     * {@code Request}, {@code Response}, or {@code Dto}.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P1</b> – DTO-named classes in core attract Jackson annotations,
     *       breaking framework isolation.</li>
     * </ul>
     */
    @Test
    @DisplayName("Core classes must not have DTO-like names")
    void rule_coreMustNotContainDtoLikeNames() {
        HexagonalArchitectureRules.coreMustNotContainDtoLikeNames().check(classes);
    }

    /**
     * Verifies that {@code adapter.web} classes do not import classes from
     * {@code adapter.persistence}.
     *
     * <h4>Business risk if it fails</h4>
     * <ul>
     *   <li><b>P1</b> – swapping in-memory for JPA persistence in Stage-2
     *       requires modifying the controller, which has no persistence tests.</li>
     * </ul>
     */
    @Test
    @DisplayName("Web adapters must not depend on persistence adapters")
    void rule_adaptersMustNotDependOnEachOther() {
        HexagonalArchitectureRules.adaptersMustNotDependOnEachOther().check(classes);
    }
}
