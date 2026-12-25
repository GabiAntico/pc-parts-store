package io.github.gabiantico.pcpartsstore.catalog.domain;

import io.github.gabiantico.pcpartsstore.shared.domain.LocalizedText;

/** One of a product's main specifications, such as "Cores: 8 / 16 threads". */
public record ProductSpec(LocalizedText name, LocalizedText value) {}
