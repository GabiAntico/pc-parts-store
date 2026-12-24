package io.github.gabiantico.pcpartsstore.shared.web;

import io.github.gabiantico.pcpartsstore.shared.domain.Money;

/** Money in a response: minor units and the currency, as the payment orchestrator writes it. */
public record MoneyResponse(long amount, String currency) {

    public static MoneyResponse from(Money money) {
        return new MoneyResponse(money.amount(), money.currency());
    }
}
