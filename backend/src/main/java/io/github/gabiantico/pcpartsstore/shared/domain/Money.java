package io.github.gabiantico.pcpartsstore.shared.domain;

import java.util.regex.Pattern;

/**
 * An amount of money in minor units (cents) of an ISO 4217 currency: ARS 1,250,000.50 is {@code 125000050} with
 * {@code ARS}. Never a floating-point number (golden rule 3, docs/PRODUCT.md).
 */
public record Money(long amount, String currency) {

    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");

    public Money {
        if (amount < 0) {
            throw new IllegalArgumentException("An amount cannot be negative: " + amount);
        }
        if (currency == null || !CURRENCY.matcher(currency).matches()) {
            throw new IllegalArgumentException("A currency is three capital letters (ISO 4217): " + currency);
        }
    }
}
