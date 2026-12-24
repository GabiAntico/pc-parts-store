package io.github.gabiantico.pcpartsstore;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * The layers inside each feature package (D-013). The features arrive in later PRs: until then the rules have
 * nothing to check, which is allowed.
 */
@AnalyzeClasses(packages = "io.github.gabiantico.pcpartsstore", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTests {

    /** Business rules are plain Java: testable without Spring, JPA or a database. */
    @ArchTest
    static final ArchRule domain_depends_only_on_java_and_itself = classes()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "..domain..")
            .allowEmptyShould(true);

    /** Use cases know their ports, never the adapters behind them or the web. */
    @ArchTest
    static final ArchRule application_does_not_depend_on_adapters = noClasses()
            .that()
            .resideInAPackage("..application..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..infrastructure..", "..web..")
            .allowEmptyShould(true);

    /** Only the web layer handles HTTP. */
    @ArchTest
    static final ArchRule only_the_web_layer_has_controllers = classes()
            .that()
            .areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
            .should()
            .resideInAPackage("..web..")
            .allowEmptyShould(true);

    /** Features may use each other's application services, but never in a circle. */
    @ArchTest
    static final ArchRule features_are_free_of_cycles = slices().matching("io.github.gabiantico.pcpartsstore.(*)..")
            .should()
            .beFreeOfCycles()
            .allowEmptyShould(true);
}
