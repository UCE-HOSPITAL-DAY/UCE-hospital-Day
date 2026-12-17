package ec.edu.uce.hospitaldia.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeJars;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;

@AnalyzeClasses(
        packages = "ec.edu.uce.hospitaldia",
        importOptions = {DoNotIncludeTests.class, DoNotIncludeJars.class})
class HexagonalArchitectureTest {

    private static final String BASE_PACKAGE = "ec.edu.uce.hospitaldia";
    private static final Set<String> BOUNDED_CONTEXTS = Set.of(
            "scheduling",
            "catalog",
            "identity",
            "audit",
            "payment",
            "notifications",
            "knowledge",
            "reporting");
    private static final String[] CONTEXT_PACKAGES = {
        "..scheduling..",
        "..catalog..",
        "..identity..",
        "..audit..",
        "..payment..",
        "..notifications..",
        "..knowledge..",
        "..reporting.."
    };

    @ArchTest
    static final ArchRule domainMustRemainIndependent =
            noClasses()
                    .that()
                    .resideInAPackage("..domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "..application..",
                            "..api..",
                            "..infrastructure..",
                            "org.springframework..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule applicationMustNotDependOnApiOrInfrastructure =
            noClasses()
                    .that()
                    .resideInAPackage("..application..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage("..api..", "..infrastructure..", "..backend..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule apiMustNotDependOnInfrastructure =
            noClasses()
                    .that()
                    .resideInAPackage("..api..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("..infrastructure..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule boundedContextsMustNotDependOnOtherContexts =
            noClasses()
                    .that()
                    .resideInAnyPackage(CONTEXT_PACKAGES)
                    .should(new ArchCondition<>("depend directly on another bounded context") {
                        @Override
                        public void check(JavaClass javaClass, ConditionEvents events) {
                            String sourceContext = contextName(javaClass.getPackageName());
                            for (Dependency dependency : javaClass.getDirectDependenciesFromSelf()) {
                                JavaClass target = dependency.getTargetClass();
                                String targetContext = contextName(target.getPackageName());

                                if (BOUNDED_CONTEXTS.contains(sourceContext)
                                        && BOUNDED_CONTEXTS.contains(targetContext)
                                        && !sourceContext.equals(targetContext)) {
                                    events.add(SimpleConditionEvent.violated(
                                            javaClass,
                                            javaClass.getName()
                                                    + " depends on "
                                                    + target.getName()
                                                    + " in another bounded context"));
                                }
                            }
                        }
                    })
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule sharedMustNotDependOnContextsOrBackend =
            noClasses()
                    .that()
                    .resideInAPackage("..shared..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "..scheduling..",
                            "..catalog..",
                            "..identity..",
                            "..audit..",
                            "..payment..",
                            "..notifications..",
                            "..knowledge..",
                            "..reporting..",
                            "..backend..")
                    .allowEmptyShould(true);

    private static String contextName(String packageName) {
        String contextPrefix = BASE_PACKAGE + ".";
        if (!packageName.startsWith(contextPrefix)) {
            return "";
        }
        String contextAndLayer = packageName.substring(BASE_PACKAGE.length() + 1);
        return contextAndLayer.split("\\.")[0];
    }
}
