package com.food.ordering.system.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.springframework.scheduling.annotation.Scheduled;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(
        packages = "com.food.ordering.system",
        importOptions = ImportOption.DoNotIncludeTests.class
)
class HexagonalArchitectureTest {

    @ArchTest
    static final ArchRule domain_layer_should_not_depend_on_adapters_or_infrastructure =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..dataaccess..",
                            "..messaging..",
                            "..application..",
                            "..container..",
                            "..infrastructure..",
                            "..kafka..",
                            "com.food.ordering.system.outbox..",
                            "com.food.ordering.system.saga..",
                            "com.food.ordering.system.order.service.ai.."
                    )
                    .because("Domain and application-service layers must stay isolated from external adapters and infrastructure modules.");

    @ArchTest
    static final ArchRule domain_layer_should_not_use_jpa_or_jackson =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "jakarta.persistence..",
                            "javax.persistence..",
                            "com.fasterxml.jackson..",
                            "org.apache.kafka..",
                            "org.apache.avro.."
                    )
                    .because("Persistence, JSON serialization, and messaging frameworks belong exclusively in outer adapters.");

    @ArchTest
    static final ArchRule domain_layer_should_not_depend_on_logging_implementations =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "ch.qos.logback..",
                            "org.springframework.boot.logging.."
                    )
                    .because("Domain and application-service layers may only log through the slf4j-api facade, never a concrete logging implementation.");

    @ArchTest
    static final ArchRule domain_layer_should_not_host_jpa_entities_or_schedulers =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().beAnnotatedWith(Entity.class)
                    .orShould().beAnnotatedWith(Table.class)
                    .orShould().beAnnotatedWith(Scheduled.class)
                    .because("JPA entities live in *-dataaccess and @Scheduled driving adapters live in *-container.");

    @ArchTest
    static final ArchRule shared_kernel_common_domain_should_stay_framework_free =
            noClasses()
                    .that().resideInAPackage("com.food.ordering.system.domain..")
                    .and().resideOutsideOfPackages(
                            "..order.service..",
                            "..payment.service..",
                            "..restaurant.service..",
                            "..customer.service.."
                    )
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "com.fasterxml.jackson..",
                            "..order.service..",
                            "..payment.service..",
                            "..restaurant.service..",
                            "..customer.service.."
                    )
                    .because("common-domain is the pure Shared Kernel and must not depend on Spring or any specific bounded context.");

    @ArchTest
    static final ArchRule adapters_should_not_depend_on_each_other =
            noClasses()
                    .that().resideInAPackage("..dataaccess..")
                    .should().dependOnClassesThat().resideInAnyPackage("..messaging..", "..application..", "..ai..")
                    .because("Driven persistence adapters must not couple to messaging, REST, or AI adapters.");

    @ArchTest
    static final ArchRule messaging_adapters_should_not_depend_on_dataaccess_or_rest =
            noClasses()
                    .that().resideInAPackage("..messaging..")
                    .should().dependOnClassesThat().resideInAnyPackage("..dataaccess..", "..application..", "..ai..")
                    .because("Messaging adapters must communicate with the application core only through ports and domain models.");

    @ArchTest
    static final ArchRule order_bounded_context_should_be_isolated =
            noClasses()
                    .that().resideInAPackage("..order.service..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..payment.service..",
                            "..restaurant.service..",
                            "..customer.service.."
                    );

    @ArchTest
    static final ArchRule payment_bounded_context_should_be_isolated =
            noClasses()
                    .that().resideInAPackage("..payment.service..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..order.service..",
                            "..restaurant.service..",
                            "..customer.service.."
                    );

    @ArchTest
    static final ArchRule restaurant_bounded_context_should_be_isolated =
            noClasses()
                    .that().resideInAPackage("..restaurant.service..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..order.service..",
                            "..payment.service..",
                            "..customer.service.."
                    );

    @ArchTest
    static final ArchRule customer_bounded_context_should_be_isolated =
            noClasses()
                    .that().resideInAPackage("..customer.service..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..order.service..",
                            "..payment.service..",
                            "..restaurant.service.."
                    );
}