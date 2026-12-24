package io.github.gabiantico.pcpartsstore.support;

import io.github.gabiantico.pcpartsstore.TestcontainersConfiguration;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * The whole API on a random port, against PostgreSQL started by Testcontainers. Every test class with this
 * annotation shares one application context, so the database starts once.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            // Lets a test count the SQL statements a request runs (N+1 checks).
            "spring.jpa.properties.hibernate.generate_statistics=true",
            "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN"
        })
@Import({TestcontainersConfiguration.class, FakeOrchestratorConfiguration.class, Api.class})
public @interface IntegrationTest {}
