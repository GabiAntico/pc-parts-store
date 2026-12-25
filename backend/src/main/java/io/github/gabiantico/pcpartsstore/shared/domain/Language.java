package io.github.gabiantico.pcpartsstore.shared.domain;

import java.util.Locale;

/** The languages the store speaks (D-029). */
public enum Language {
    ENGLISH("en"),
    SPANISH("es");

    private final String code;

    Language(String code) {
        this.code = code;
    }

    /** The locale's language, whatever its country; English for one the store does not speak. */
    public static Language of(Locale locale) {
        return SPANISH.code.equals(locale.getLanguage()) ? SPANISH : ENGLISH;
    }

    /** As ISO 639-1 writes it, such as {@code es}. */
    public String code() {
        return code;
    }
}
