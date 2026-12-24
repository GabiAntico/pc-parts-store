package io.github.gabiantico.pcpartsstore.order.domain;

/** Who buys: there are no accounts, so an order carries its customer (docs/PRODUCT.md). */
public record Customer(String name, String email) {

    public Customer {
        if (name == null || name.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("A customer has a name and an email");
        }
    }
}
