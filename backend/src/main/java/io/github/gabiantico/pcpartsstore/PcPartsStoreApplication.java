package io.github.gabiantico.pcpartsstore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The store's API. Each feature (catalog, cart, orders, payments…) is a package of its own, with its
 * {@code domain}, {@code application}, {@code infrastructure} and {@code web} layers (D-002, D-013).
 */
@SpringBootApplication
public class PcPartsStoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(PcPartsStoreApplication.class, args);
    }
}
