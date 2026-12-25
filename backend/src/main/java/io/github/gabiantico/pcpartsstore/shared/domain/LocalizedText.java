package io.github.gabiantico.pcpartsstore.shared.domain;

/** A text the customer reads, in every language of the store: one is never missing. */
public record LocalizedText(String english, String spanish) {

    public LocalizedText {
        if (english == null || english.isBlank() || spanish == null || spanish.isBlank()) {
            throw new IllegalArgumentException("A text is written in every language: " + english + " / " + spanish);
        }
    }

    public String in(Language language) {
        return switch (language) {
            case ENGLISH -> english;
            case SPANISH -> spanish;
        };
    }
}
