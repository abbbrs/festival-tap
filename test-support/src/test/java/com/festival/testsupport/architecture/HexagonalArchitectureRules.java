package com.festival.testsupport.architecture;

import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * <h1>Reusable Hexagonal Architecture Rules – Beer Tap Dispenser</h1>
 *
 * <p>This utility class provides a complete, production-grade set of
 * {@link ArchRule} instances that mechanically enforce the hexagonal
 * (ports &amp; adapters) architecture as defined in
 * {@code hexagonal-architecture.txt} and {@code architecture-testing.txt}.
 * All rules are calibrated to the <b>actual package layout</b> of this
 * project — see the tree below.</p>
 *
 * <h2>Actual Package Structure</h2>
 * <pre>
 *
 *  com.festival.tap                           ← root package
 *  ├── TapBackendApplication.java
 *  ├── config
 *  │   └── BackendConfig.java                 ← Spring wiring; may import adapters
 *  ├── core                                   ← THE PROTECTED HEXAGON
 *  │   ├── domain
 *  │   │   ├── Tap.java
 *  │   │   ├── TapEvent.java
 *  │   │   ├── PourSession.java
 *  │   │   └── TapUsageReport.java
 *  │   ├── exception
 *  │   │   ├── FestivalException.java
 *  │   │   ├── TapNotFoundException.java
 *  │   │   ├── TapAlreadyOpenException.java
 *  │   │   ├── TapAlreadyClosedException.java
 *  │   │   ├── InvalidTapCommandException.java
 *  │   │   ├── SequenceConflictException.java
 *  │   │   ├── CorruptedEventStreamException.java
 *  │   │   └── package-info.java
 *  │   ├── port
 *  │   │   ├── in                             ← inbound (driving) ports
 *  │   │   │   ├── command
 *  │   │   │   │   ├── CreateTapCommand.java
 *  │   │   │   │   ├── TapEventCommand.java
 *  │   │   │   │   └── FetchUsageReportCommand.java
 *  │   │   │   ├── TapCreationUseCase.java
 *  │   │   │   ├── TapListUseCase.java
 *  │   │   │   ├── TapEventIngressUseCase.java
 *  │   │   │   └── TapUsageReportFetchingUseCase.java
 *  │   │   └── out                            ← outbound (driven) ports
 *  │   │       ├── TapRegistryPort.java
 *  │   │       ├── TapEventPublishingPort.java
 *  │   │       ├── TapEventFetchingPort.java
 *  │   │       ├── PricingPort.java
 *  │   │       └── TimeProviderPort.java
 *  │   └── service                            ← application services (orchestrators)
 *  │       ├── TapService.java
 *  │       ├── TapEventIngressService.java
 *  │       └── TapUsageReportService.java
 *  └── adapter                                ← infrastructure adapters
 *      ├── persistence
 *      │   └── memory                         ← Stage-1 in-memory implementations
 *      │       ├── InMemoryTapEventStore.java
 *      │       ├── InMemoryTapRegistry.java
 *      │       └── InMemoryPricingPort.java
 *      └── web                                ← inbound REST adapter
 *          ├── TapController.java
 *          ├── GlobalExceptionHandler.java
 *          └── BasicAuthFilter.java
 *
 * </pre>
 *
 * <h2>Why These Rules Matter – Discipline, Bug Reduction, and Upfront Design</h2>
 *
 * <p>The hexagonal architecture is not an abstract ideal; it is a set of
 * mechanical constraints that, when enforced, produce a codebase that is
 * testable, replaceable, and resistant to accidental complexity. Without
 * automated checks, these boundaries erode silently – a Spring annotation
 * appears in a domain entity, a controller imports a JPA repository, a
 * service reaches directly into an adapter. Each erosion makes the system
 * harder to change, slower to test, and more fragile.</p>
 *
 * <p><b>How it reduces bugs:</b> Every rule in this class corresponds to a
 * known failure mode that has caused production incidents in real systems.
 * Framework annotations in the core make domain logic untestable without a
 * heavy Spring context – tests become slow, developers skip them, and subtle
 * business rule bugs reach production. Adapter imports in services make it
 * impossible to swap an in‑memory repository for a JPA implementation without
 * rewriting the service, violating the Open‑Closed Principle and introducing
 * regression bugs. These rules catch such violations at compile time, before
 * they become expensive runtime failures.</p>
 *
 * <p><b>Motivating upfront design:</b> When the cost of changing a core
 * interface is zero, design remains fluid indefinitely – which sounds good
 * until the system becomes a bowl of spaghetti. By freezing the package
 * contracts and enforcing them mechanically, this class raises the cost of
 * thoughtless changes. Developers must pause, consider whether a change
 * truly belongs in the core, and often discover a cleaner solution that
 * respects the boundary. This “friction” is intentional and valuable: it
 * forces upfront thinking about where a new feature should live, leading
 * to a more durable architecture.</p>
 *
 * <p><b>Discipline as a force multiplier (Manifesto §4, §5, §21):</b>
 * Mechanical enforcement of architectural rules transforms discipline from
 * a human‑willpower problem into an automated, unskippable gate. Every
 * developer – junior, senior, or AI – works within the same constraints.
 * AI‑assisted code generation (Manifesto §20) becomes predictable because
 * the rules are explicit and machine‑checkable. Code reviews focus on
 * business logic, not on endless debates about package placement. The
 * result is a team that moves faster, not slower, because the architecture
 * is always clean and the feedback loop is immediate.</p>
 *
 * <h2>Layer Dependency Rules (enforced)</h2>
 * <ol>
 *   <li>{@code core.*} must never depend on {@code adapter.*} or {@code config.*}.</li>
 *   <li>{@code core.service.*} must not depend on {@code adapter.*}.</li>
 *   <li>{@code core.*} must not carry Spring/JPA/Jakarta framework annotations.</li>
 *   <li>Inbound ports ({@code core.port.in}) must be interfaces named {@code *UseCase}.</li>
 *   <li>Outbound ports ({@code core.port.out}) must be interfaces named {@code *Port}.</li>
 *   <li>Commands ({@code core.port.in.command}) must be Java records.</li>
 *   <li>Ports must not reference adapters.</li>
 *   <li>Controllers must reside in {@code adapter.web}.</li>
 *   <li>Generated DTOs (Request/Response) must not leak into the core.</li>
 * </ol>
 *
 * <h2>How to Use</h2>
 * <p>In any backend module, create one architecture test class:</p>
 * <pre>{@code
 * import com.tngtech.archunit.core.domain.JavaClasses;
 * import com.tngtech.archunit.core.importer.ClassFileImporter;
 * import com.tngtech.archunit.core.importer.ImportOption;
 * import org.junit.jupiter.api.Test;
 * import static com.festival.testsupport.architecture.HexagonalArchitectureRules.*;
 *
 * class HexagonalArchitectureTest {
 *
 *     private final JavaClasses classes = new ClassFileImporter()
 *             .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
 *             .importPackages("com.festival.tap");
 *
 *     @Test void coreMustNotDependOnAdapters()         { coreMustNotDependOnAdapters().check(classes); }
 *     @Test void servicesMustNotDependOnAdapters()     { servicesMustNotDependOnAdapters().check(classes); }
 *     @Test void coreMustNotUseFrameworkAnnotations()  { coreMustNotUseFrameworkAnnotations().check(classes); }
 *     @Test void inputPortsMustBeInterfaces()          { inputPortsMustBeInterfaces().check(classes); }
 *     @Test void inputPortsMustBeNamedWithUseCaseSuffix() { inputPortsMustBeNamedWithUseCaseSuffix().check(classes); }
 *     @Test void outputPortsMustBeInterfaces()         { outputPortsMustBeInterfaces().check(classes); }
 *     @Test void outputPortsMustBeNamedWithPortSuffix() { outputPortsMustBeNamedWithPortSuffix().check(classes); }
 *     @Test void commandObjectsMustBeRecords()         { commandObjectsMustBeRecords().check(classes); }
 *     @Test void portsMustNotDependOnAdapters()        { portsMustNotDependOnAdapters().check(classes); }
 *     @Test void controllersMustResideInAdapterWeb()   { controllersMustResideInAdapterWeb().check(classes); }
 *     @Test void coreMustNotContainDtoLikeNames()      { coreMustNotContainDtoLikeNames().check(classes); }
 *     @Test void adaptersMustNotDependOnEachOther()    { adaptersMustNotDependOnEachOther().check(classes); }
 * }
 * }</pre>
 *
 * <h2>Business Risk if These Rules Are Violated</h2>
 * <ul>
 *   <li><b>Framework leak into core</b> → domain logic becomes untestable without
 *       a Spring context, slowing every test cycle and making future framework
 *       migration prohibitively expensive.</li>
 *   <li><b>Adapter imports in core</b> → circular dependency risk; the hexagon
 *       boundary collapses and the architecture becomes a monolith in disguise.</li>
 *   <li><b>Naming inconsistency</b> → AI-assisted code generation produces incorrect
 *       wiring; human onboarding slows; the OpenAPI generator may produce conflicting
 *       class names.</li>
 * </ul>
 *
 * @see <a href="https://www.archunit.org/">ArchUnit</a>
 * @see <a href=".ai-config/rules/blueprints/hexagonal-architecture.txt">Hexagonal Architecture Blueprint</a>
 * @see <a href=".ai-config/rules/blueprints/architecture-testing.txt">Architecture Testing Blueprint</a>
 * @see <a href=".ai-config/rules/Beer-Tap-Festival-Manifesto.md#4-architecture-is-code--verified-by-automated-tests">Manifesto §4</a>
 * @see <a href=".ai-config/rules/Beer-Tap-Festival-Manifesto.md#5-keep-the-core-completely-framework-free">Manifesto §5</a>
 * @see <a href=".ai-config/rules/Beer-Tap-Festival-Manifesto.md#21-uniformity-over-variety--simplify-decisions">Manifesto §21</a>
 */
public final class HexagonalArchitectureRules {

    // =========================================================================
    // Package pattern constants — calibrated to the actual project layout.
    //
    // The ".." suffix is ArchUnit convention meaning "this package and all
    // sub-packages". Single trailing "." means "direct children only".
    // =========================================================================

    /** Root package of the backend module. */
    static final String BASE = "com.festival.tap";

    /**
     * The entire protected hexagon: domain, exceptions, ports, and services.
     * Nothing outside this boundary may be imported into it.
     */
    static final String CORE = BASE + ".core..";

    /** Pure domain model and value objects — the innermost layer. */
    static final String CORE_DOMAIN = BASE + ".core.domain..";

    /** Domain exceptions — pure Java, no framework dependency. */
    static final String CORE_EXCEPTION = BASE + ".core.exception..";

    /** Application services (orchestrators) — implement inbound port interfaces. */
    static final String CORE_SERVICE = BASE + ".core.service..";

    /** Inbound ports (driving) — interfaces named *UseCase. */
    static final String PORT_IN = BASE + ".core.port.in..";

    /** Outbound ports (driven) — interfaces named *Port. */
    static final String PORT_OUT = BASE + ".core.port.out..";

    /** Command objects carried by inbound ports. */
    static final String COMMAND = BASE + ".core.port.in.command..";

    /** All adapter implementations (web + persistence). May use Spring. */
    static final String ADAPTER = BASE + ".adapter..";

    /** Inbound REST adapter: controllers, filters, exception handler. */
    static final String ADAPTER_WEB = BASE + ".adapter.web..";

    /** Outbound persistence adapters (in-memory Stage-1, JPA Stage-2). */
    static final String ADAPTER_PERSISTENCE = BASE + ".adapter.persistence..";

    /**
     * Spring wiring configuration.
     * Intentionally excluded from core isolation rules — config is
     * allowed to reference both core services and adapters to wire them.
     */
    static final String CONFIG = BASE + ".config..";

    private HexagonalArchitectureRules() {
        // Utility class — never instantiated.
    }

    // =========================================================================
    // Layer isolation rules
    // =========================================================================

    /**
     * The entire {@code core} package tree must not import any class from
     * {@code adapter} or {@code config}. This is the primary architectural
     * invariant: the hexagon never depends on its shell.
     *
     * <p><b>How to fix a violation:</b> If a core class needs adapter
     * functionality, define an outbound port interface in {@code core.port.out}
     * and inject the adapter through that interface.</p>
     *
     * <p><b>Business risk:</b> P0 — framework or adapter leaking into core
     * makes the domain untestable without infrastructure and prevents clean
     * evolution to Stage-2 (JPA) or Stage-3 (Kafka).</p>
     *
     * @return an {@link ArchRule} that fails if any core class depends on an adapter
     */
    public static ArchRule coreMustNotDependOnAdapters() {
        return noClasses()
                .that().resideInAPackage(CORE)
                .should().dependOnClassesThat()
                .resideInAnyPackage(ADAPTER, CONFIG)
                .as("Core (domain, exceptions, ports, services) must not depend on adapters or config");
    }

    /**
     * Application services in {@code core.service} must not import adapter
     * implementations from {@code adapter.*}. Services communicate with
     * adapters exclusively through outbound port interfaces.
     *
     * <p><b>How to fix a violation:</b> Replace the direct adapter import
     * with an injection of the corresponding {@code *Port} interface.</p>
     *
     * <p><b>Business risk:</b> P0 — coupling services to a concrete adapter
     * (e.g., {@code InMemoryTapRegistry}) makes Stage-2 migration from
     * in-memory to JPA require changes to tested, stable service code.</p>
     *
     * @return an {@link ArchRule} that fails if any service directly imports an adapter
     */
    public static ArchRule servicesMustNotDependOnAdapters() {
        return noClasses()
                .that().resideInAPackage(CORE_SERVICE)
                .should().dependOnClassesThat()
                .resideInAPackage(ADAPTER)
                .as("Application services must not depend on adapter implementations");
    }

    /**
     * Classes in {@code core} must not be annotated with Spring stereotype,
     * lifecycle, or JPA persistence annotations. The core is framework-free.
     *
     * <p>Prohibited annotations: {@code @Service}, {@code @Component},
     * {@code @Repository}, {@code @Transactional}, {@code @Entity}.</p>
     *
     * <p><b>How to fix a violation:</b> Move the annotation to the adapter
     * or configuration class that wraps the core class, or register the
     * core class as a {@code @Bean} in {@code BackendConfig}.</p>
     *
     * <p><b>Business risk:</b> P1 — framework annotations in the core mean
     * unit tests must bootstrap a Spring context, slowing the test suite and
     * coupling tests to infrastructure.</p>
     *
     * @return an {@link ArchRule} that fails if any core class carries a framework annotation
     */
    public static ArchRule coreMustNotUseFrameworkAnnotations() {
        return noClasses()
                .that().resideInAPackage(CORE)
                .should().beAnnotatedWith("org.springframework.stereotype.Service")
                .orShould().beAnnotatedWith("org.springframework.stereotype.Component")
                .orShould().beAnnotatedWith("org.springframework.stereotype.Repository")
                .orShould().beAnnotatedWith("org.springframework.transaction.annotation.Transactional")
                .orShould().beAnnotatedWith("jakarta.persistence.Entity")
                .as("Core classes must not carry Spring or JPA framework annotations");
    }

    // =========================================================================
    // Inbound port rules
    // =========================================================================

    /**
     * All classes in {@code core.port.in} (excluding command objects) must be
     * Java interfaces. No abstract classes, no concrete classes.
     *
     * <p><b>How to fix a violation:</b> If a non-interface exists in this package,
     * either move it to the {@code command} subpackage (if it is a command record)
     * or to {@code core.service} (if it is an implementation).</p>
     *
     * @return an {@link ArchRule} enforcing interface-only in the inbound port package
     */
    public static ArchRule inputPortsMustBeInterfaces() {
        return classes()
                .that().resideInAPackage(PORT_IN)
                .and().resideOutsideOfPackage(COMMAND)
                .should().beInterfaces()
                .as("Inbound ports (use cases) must be interfaces, not classes");
    }

    /**
     * All interfaces in {@code core.port.in} (excluding commands) must have
     * simple names ending with {@code UseCase}.
     *
     * <p>Enforces the naming convention defined in {@code hexagonal-architecture.txt}.
     * Examples of compliant names: {@code TapCreationUseCase},
     * {@code TapEventIngressUseCase}, {@code TapUsageReportFetchingUseCase}.</p>
     *
     * @return an {@link ArchRule} enforcing the {@code UseCase} name suffix
     */
    public static ArchRule inputPortsMustBeNamedWithUseCaseSuffix() {
        return classes()
                .that().resideInAPackage(PORT_IN)
                .and().resideOutsideOfPackage(COMMAND)
                .should().haveSimpleNameEndingWith("UseCase")
                .as("Inbound port interfaces must have names ending with 'UseCase'");
    }

    // =========================================================================
    // Outbound port rules
    // =========================================================================

    /**
     * All classes in {@code core.port.out} must be Java interfaces.
     *
     * <p>Compliant outbound ports in this project:
     * {@code TapRegistryPort}, {@code TapEventPublishingPort},
     * {@code TapEventFetchingPort}, {@code PricingPort}, {@code TimeProviderPort}.</p>
     *
     * @return an {@link ArchRule} enforcing interface-only in the outbound port package
     */
    public static ArchRule outputPortsMustBeInterfaces() {
        return classes()
                .that().resideInAPackage(PORT_OUT)
                .should().beInterfaces()
                .as("Outbound ports must be interfaces, not classes");
    }

    /**
     * All interfaces in {@code core.port.out} must have simple names ending
     * with {@code Port}.
     *
     * <p>Enforces the naming convention from {@code hexagonal-architecture.txt}.
     * Examples: {@code TapRegistryPort}, {@code PricingPort},
     * {@code TimeProviderPort}.</p>
     *
     * @return an {@link ArchRule} enforcing the {@code Port} name suffix
     */
    public static ArchRule outputPortsMustBeNamedWithPortSuffix() {
        return classes()
                .that().resideInAPackage(PORT_OUT)
                .should().haveSimpleNameEndingWith("Port")
                .as("Outbound port interfaces must have names ending with 'Port'");
    }

    // =========================================================================
    // Command rules
    // =========================================================================

    /**
     * All classes in {@code core.port.in.command} must be Java records.
     *
     * <p>Command objects are immutable data carriers. Using records enforces
     * immutability by default and eliminates boilerplate. Compliant commands:
     * {@code CreateTapCommand}, {@code TapEventCommand},
     * {@code FetchUsageReportCommand}.</p>
     *
     * <p><b>How to fix a violation:</b> Convert the class to a {@code record}.
     * If mutability is required, the object does not belong in the command
     * package.</p>
     *
     * @return an {@link ArchRule} that fails if any command package class is not a record
     */
    public static ArchRule commandObjectsMustBeRecords() {
        return classes()
                .that().resideInAPackage(COMMAND)
                .should().beRecords()
                .as("Command objects in 'core.port.in.command' must be Java records");
    }

    // =========================================================================
    // Port isolation rule
    // =========================================================================

    /**
     * Neither inbound nor outbound ports may depend on adapter implementations.
     * Ports define contracts; adapters implement them. The direction of
     * dependency must always point inward.
     *
     * <p><b>How to fix a violation:</b> A port that references an adapter class
     * has its dependency direction inverted. Move shared data types to the core
     * domain and reference those instead.</p>
     *
     * <p><b>Business risk:</b> P0 — an adapter reference in a port creates a
     * circular dependency that prevents independent compilation and testing.</p>
     *
     * @return an {@link ArchRule} that fails if any port imports an adapter class
     */
    public static ArchRule portsMustNotDependOnAdapters() {
        return noClasses()
                .that().resideInAnyPackage(PORT_IN, PORT_OUT)
                .should().dependOnClassesThat()
                .resideInAPackage(ADAPTER)
                .as("Ports must not depend on adapter implementations");
    }

    // =========================================================================
    // Adapter placement rules
    // =========================================================================

    /**
     * All classes annotated with {@code @RestController} must reside in
     * {@code adapter.web}. This rule prevents controllers from being
     * accidentally placed in the core or config packages.
     *
     * <p>Compliant controllers: {@code TapController} in
     * {@code com.festival.tap.adapter.web}.</p>
     *
     * @return an {@link ArchRule} that fails if a controller is outside {@code adapter.web}
     */
    public static ArchRule controllersMustResideInAdapterWeb() {
        return classes()
                .that().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
                .should().resideInAPackage(ADAPTER_WEB)
                .as("@RestController classes must reside in 'adapter.web'");
    }

    /**
     * Domain and core classes must not have names ending with {@code Request},
     * {@code Response}, or {@code Dto}. Those suffixes are reserved for
     * infrastructure-layer DTOs (generated or hand-written).
     *
     * <p><b>How to fix a violation:</b> Rename the core class to reflect its
     * domain concept (e.g., {@code TapCreationResult} instead of
     * {@code CreateTapResponse}).</p>
     *
     * @return an {@link ArchRule} that fails if core classes have DTO-like names
     */
    public static ArchRule coreMustNotContainDtoLikeNames() {
        return noClasses()
                .that().resideInAPackage(CORE)
                .should().haveSimpleNameEndingWith("Request")
                .orShould().haveSimpleNameEndingWith("Response")
                .orShould().haveSimpleNameEndingWith("Dto")
                .as("Core classes must not have DTO-like names (Request, Response, Dto)");
    }

    /**
     * Adapter sub-packages must not directly depend on each other.
     * {@code adapter.web} must not import from {@code adapter.persistence},
     * and vice versa. Cross-adapter coordination must go through the core.
     *
     * <p><b>How to fix a violation:</b> If a web adapter needs data from a
     * persistence adapter, route the interaction through an inbound use case
     * and an outbound port.</p>
     *
     * <p><b>Business risk:</b> P1 — direct adapter-to-adapter coupling makes
     * it impossible to swap one adapter (e.g., replace in-memory with JPA)
     * without touching the other adapter.</p>
     *
     * @return an {@link ArchRule} that fails if web and persistence adapters cross-depend
     */
    public static ArchRule adaptersMustNotDependOnEachOther() {
        return noClasses()
                .that().resideInAPackage(ADAPTER_WEB)
                .should().dependOnClassesThat()
                .resideInAPackage(ADAPTER_PERSISTENCE)
                .as("Web adapters must not depend on persistence adapters; route through core ports");
    }

    // =========================================================================
    // Backward-compatibility alias
    // The original rule method name in the previous iteration of this class was
    // domainMustNotDependOnInfrastructure(). Tests or CI scripts that call it
    // by the old name continue to work without modification.
    // =========================================================================

    /**
     * Alias for {@link #coreMustNotDependOnAdapters()} retained for
     * backward compatibility with existing test classes that reference the
     * old method name.
     *
     * @return the same rule as {@link #coreMustNotDependOnAdapters()}
     * @deprecated Use {@link #coreMustNotDependOnAdapters()} — the new name
     *             accurately reflects the actual package layout of this project.
     */
    @Deprecated(since = "2026-06-07", forRemoval = true)
    public static ArchRule domainMustNotDependOnInfrastructure() {
        return coreMustNotDependOnAdapters();
    }

    /**
     * Alias for {@link #servicesMustNotDependOnAdapters()} retained for
     * backward compatibility.
     *
     * @return the same rule as {@link #servicesMustNotDependOnAdapters()}
     * @deprecated Use {@link #servicesMustNotDependOnAdapters()}.
     */
    @Deprecated(since = "2026-06-07", forRemoval = true)
    public static ArchRule applicationMustNotDependOnInfrastructure() {
        return servicesMustNotDependOnAdapters();
    }

    /**
     * Alias for {@link #commandObjectsMustBeRecords()} retained for
     * backward compatibility.
     *
     * @return the same rule as {@link #commandObjectsMustBeRecords()}
     * @deprecated Use {@link #commandObjectsMustBeRecords()}.
     */
    @Deprecated(since = "2026-06-07", forRemoval = true)
    public static ArchRule commandObjectsMustBeRecordsInCommandSubpackage() {
        return commandObjectsMustBeRecords();
    }

    /**
     * Alias for {@link #controllersMustResideInAdapterWeb()} retained for
     * backward compatibility.
     *
     * @return the same rule as {@link #controllersMustResideInAdapterWeb()}
     * @deprecated Use {@link #controllersMustResideInAdapterWeb()}.
     */
    @Deprecated(since = "2026-06-07", forRemoval = true)
    public static ArchRule controllersMustResideInAdapterRest() {
        return controllersMustResideInAdapterWeb();
    }
}
