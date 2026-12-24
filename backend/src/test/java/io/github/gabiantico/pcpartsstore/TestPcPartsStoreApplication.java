package io.github.gabiantico.pcpartsstore;

import org.springframework.boot.SpringApplication;

/** Runs the API locally against a PostgreSQL started by Testcontainers: no database to set up. */
public class TestPcPartsStoreApplication {

    public static void main(String[] args) {
        SpringApplication.from(PcPartsStoreApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
