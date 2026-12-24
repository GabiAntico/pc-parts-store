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

    public static Money zero(String currency) {
        return new Money(0, currency);
    }

    /** @throws IllegalArgumentException when the currencies differ: pesos and dollars never add up */
    public Money plus(Money other) {
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Cannot add " + other.currency + " to " + currency);
        }
        return new Money(Math.addExact(amount, other.amount), currency);
    }

    /** The price of {@code quantity} units. */
    public Money times(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("A quantity cannot be negative: " + quantity);
        }
        return new Money(Math.multiplyExact(amount, quantity), currency);
    }
}
