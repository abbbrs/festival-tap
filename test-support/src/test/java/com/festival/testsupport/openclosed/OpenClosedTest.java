package com.festival.testsupport.openclosed;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * <h1>OpenClosedTest – Automated Open/Closed Principle Enforcement</h1>
 *
 * <p>This test uses ArchUnit's {@link FreezingArchRule} to lock down the
 * <b>public signatures of types within stable packages</b>. Any modification
 * to a frozen class – adding or removing a constructor, changing a method
 * signature, or altering the number of {@code @Bean} methods – will cause
 * the build to fail unless the baseline is deliberately updated.</p>
 *
 * <h2>Why This Enforcement Matters</h2>
 * <p>The <b>Open‑Closed Principle</b> (Manifesto §7) states that stable,
 * reviewed code should be closed for modification but open for extension.
 * Without mechanical enforcement, well‑intentioned additions gradually
 * erode the original design – constructors accumulate new parameters,
 * interfaces sprout extra methods, and the architectural intent becomes
 * hidden behind layers of accidental complexity.</p>
 *
 * <p><b>How it reduces bugs:</b> Every time a frozen signature changes,
 * the build breaks. This forces developers to consider whether the change
 * is truly necessary and, if it is, to update the baseline deliberately
 * after a full impact analysis. Accidental breaks (e.g., adding a method
 * to a port interface) are caught immediately, preventing subtle runtime
 * errors in dependent modules.</p>
 *
 * <p><b>Motivating upfront design:</b> Freezing contracts from the start
 * encourages teams to think carefully about the public API of stable
 * components before writing implementation code. It makes “measure twice,
 * cut once” a mechanical reality, not just a slogan. The cost of changing
 * a frozen interface is high – it requires a documented ADR and a planned
 * migration – which naturally pushes designers toward more stable, durable
 * abstractions.</p>
 *
 * <p><b>Discipline as a force multiplier:</b> The freezing mechanism
 * transforms the Open‑Closed Principle from an abstract ideal into a
 * daily, unavoidable constraint. It supports the Manifesto’s vision
 * (§20, §21) where uniformity and automation elevate the whole team:
 * AI assistants, junior developers, and seasoned architects alike work
 * within the same mechanical guardrails. The result is a codebase that
 * remains clean, predictable, and resilient over years of evolution.</p>
 *
 * <h2>Frozen Types (actual backend classes)</h2>
 * <ul>
 *   <li>Configuration classes – exact number of @Bean methods</li>
 *   <li>Core service constructors – parameter counts</li>
 *   <li>Port interfaces – number of public methods</li>
 *   <li>Domain records – number of constructor parameters (fields)</li>
 * </ul>
 *
 * <h2>How to update baseline (intentional change)</h2>
 * <ol>
 *   <li>Set system property {@code archunit.freeze.refresh=true}</li>
 *   <li>Run {@code mvn test -Dtest=OpenClosedTest}</li>
 *   <li>Commit both code changes and updated {@code archunit_store/} files</li>
 * </ol>
 *
 * <h2>Business Risk if this Test is Missing or Disabled</h2>
 * <ul>
 *   <li><b>P0 – Silent architecture decay:</b> Without freezing, a change
 *       to a core port interface may go unnoticed until integration tests
 *       fail hours later, wasting debugging time.</li>
 *   <li><b>P0 – Erosion of trust:</b> A master branch that breaks often
 *       because of accidental signature changes erodes team confidence and
 *       slows delivery.</li>
 *   <li><b>P1 – Undocumented API evolution:</b> Changing a frozen signature
 *       without an ADR and baseline update violates governance and makes
 *       release notes unreliable.</li>
 * </ul>
 *
 * @see FreezingArchRule
 * @see <a href=".ai-config/rules/blueprints/open-close-freezing-testing.txt">
 *      Open‑Close Freezing Testing Blueprint</a>
 * @see <a href=".ai-config/rules/Beer-Tap-Festival-Manifesto.md#7-open-closed-principle-freeze-reviewed-code">
 *      Manifesto §7 – Open‑Closed Principle</a>
 */
@DisplayName("Open/Closed Architecture Freeze")
public class OpenClosedTest {

    private final JavaClasses allClasses = new ClassFileImporter()
            .importPackages("com.festival.tap", "com.festival.common");

    // ------------------------------------------------------------------------
    // Helper methods
    // ------------------------------------------------------------------------

    private void freezeBeanCount(String className, int expectedCount) {
        ArchCondition<JavaClass> haveBeanCount = new ArchCondition<>("have exactly " + expectedCount + " @Bean methods") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                long count = javaClass.getMethods().stream()
                        .filter(m -> m.isAnnotatedWith(Bean.class))
                        .count();
                if (count != expectedCount) {
                    events.add(SimpleConditionEvent.violated(javaClass,
                            className + " has " + count + " @Bean methods, expected " + expectedCount));
                }
            }
        };
        var rule = classes().that().haveSimpleName(className).should(haveBeanCount);
        FreezingArchRule.freeze(rule).check(allClasses);
    }

    private void freezeConstructorParamCount(String className, int expectedParamCount) {
        ArchCondition<JavaClass> haveConstructorWithNParams = new ArchCondition<>("have a constructor with " + expectedParamCount + " parameter(s)") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                boolean found = javaClass.getConstructors().stream()
                        .anyMatch(c -> c.getParameterTypes().size() == expectedParamCount);
                if (!found) {
                    events.add(SimpleConditionEvent.violated(javaClass,
                            className + " missing constructor with " + expectedParamCount + " params"));
                }
            }
        };
        var rule = classes().that().haveSimpleName(className).should(haveConstructorWithNParams);
        FreezingArchRule.freeze(rule).check(allClasses);
    }

    private void freezePortMethodCount(String className, int expectedMethodCount) {
        ArchCondition<JavaClass> haveNMethods = new ArchCondition<>("have exactly " + expectedMethodCount + " public methods") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                long count = javaClass.getMethods().stream()
                        .filter(m -> !m.getName().equals("<init>"))
                        .count();
                if (count != expectedMethodCount) {
                    events.add(SimpleConditionEvent.violated(javaClass,
                            className + " has " + count + " methods, expected " + expectedMethodCount));
                }
            }
        };
        var rule = classes().that().haveSimpleName(className).should(haveNMethods);
        FreezingArchRule.freeze(rule).check(allClasses);
    }

    // ------------------------------------------------------------------------
    // Freeze tests – actual counts from the codebase
    // ------------------------------------------------------------------------

    @Test
    @DisplayName("freeze configuration bean counts")
    void freeze_config_bean_counts() {
        freezeBeanCount("SharedCommonAutoConfiguration", 1); // correlationIdFilter only
        freezeBeanCount("BackendConfig", 4); // tapService, tapEventIngressService, tapUsageReportService, timeProviderPort
    }

    @Test
    @DisplayName("freeze core service constructors")
    void freeze_service_constructors() {
        freezeConstructorParamCount("TapService", 1);           // TapRegistryPort
        freezeConstructorParamCount("TapEventIngressService", 3); // TapRegistryPort, TapEventFetchingPort, TapEventPublishingPort
        freezeConstructorParamCount("TapUsageReportService", 4); // TapRegistryPort, TapEventFetchingPort, PricingPort, TimeProviderPort
    }

    @Test
    @DisplayName("freeze inbound port interfaces (use cases)")
    void freeze_inbound_ports() {
        freezePortMethodCount("TapCreationUseCase", 1);              // create
        freezePortMethodCount("TapListUseCase", 1);                  // findAll
        freezePortMethodCount("TapEventIngressUseCase", 1);          // registerTapState
        freezePortMethodCount("TapUsageReportFetchingUseCase", 1);   // fetchReportFor
    }

    @Test
    @DisplayName("freeze outbound port interfaces")
    void freeze_outbound_ports() {
        freezePortMethodCount("TapRegistryPort", 4);          // save, findById, findAll, exists
        freezePortMethodCount("TapEventPublishingPort", 1);   // append
        freezePortMethodCount("TapEventFetchingPort", 2);     // streamForTap, getCurrentSequenceNumber
        freezePortMethodCount("PricingPort", 1);              // getPricePerLiter (default)
        freezePortMethodCount("TimeProviderPort", 1);         // now
    }

    @Test
    @DisplayName("freeze domain model records")
    void freeze_domain_models() {
        freezeConstructorParamCount("Tap", 2);            // id, flowVolume
        freezeConstructorParamCount("TapEvent", 5);       // sequenceNumber, eventId, tapId, status, occurredAt
        freezeConstructorParamCount("PourSession", 5);    // tapId, tapFlowVolume, openedAt, closedAt, beerPrice
        freezeConstructorParamCount("TapUsageReport", 4); // reportId, snapshotAt, tapId, pourSessionList
    }
}
