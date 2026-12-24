package io.github.gabiantico.pcpartsstore.catalog.domain;

/** A shelf of the store, such as processors or graphics cards. Its slug names it in addresses. */
public record Category(String slug, String name) {}
