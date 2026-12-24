package io.github.gabiantico.pcpartsstore.catalog.domain;

/** One of a product's main specifications, such as "Cores: 8 / 16 threads". */
public record ProductSpec(String name, String value) {}
