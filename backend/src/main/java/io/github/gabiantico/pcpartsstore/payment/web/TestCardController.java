package io.github.gabiantico.pcpartsstore.payment.web;

import io.github.gabiantico.pcpartsstore.payment.domain.TestCard;
import io.github.gabiantico.pcpartsstore.shared.domain.Language;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/test-cards")
@Tag(name = "Checkout")
class TestCardController {

    @GetMapping
    @Operation(
            summary = "The test cards a customer can pay with",
            description = "Each one is a test token of the payment orchestrator: there are no real cards here.")
    List<TestCardResponse> testCards(Language language) {
        return Arrays.stream(TestCard.values())
                .map(card -> TestCardResponse.from(card, language))
                .toList();
    }

    record TestCardResponse(String id, String label, String description) {
        static TestCardResponse from(TestCard card, Language language) {
            return new TestCardResponse(
                    card.id(), card.label().in(language), card.description().in(language));
        }
    }
}
