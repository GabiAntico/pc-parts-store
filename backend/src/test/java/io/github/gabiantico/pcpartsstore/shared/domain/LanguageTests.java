package io.github.gabiantico.pcpartsstore.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Locale;
import org.junit.jupiter.api.Test;

class LanguageTests {

    @Test
    void a_locale_is_its_language_whatever_its_country_and_english_when_the_store_does_not_speak_it() {
        assertThat(Language.of(Locale.of("es", "AR"))).isEqualTo(Language.SPANISH);
        assertThat(Language.of(Locale.of("es"))).isEqualTo(Language.SPANISH);
        assertThat(Language.of(Locale.US)).isEqualTo(Language.ENGLISH);
        assertThat(Language.of(Locale.FRANCE)).isEqualTo(Language.ENGLISH);
    }

    @Test
    void a_text_is_written_in_every_language() {
        var text = new LocalizedText("Storage", "Almacenamiento");

        assertThat(text.in(Language.ENGLISH)).isEqualTo("Storage");
        assertThat(text.in(Language.SPANISH)).isEqualTo("Almacenamiento");
        assertThatIllegalArgumentException().isThrownBy(() -> new LocalizedText("Storage", " "));
        assertThatIllegalArgumentException().isThrownBy(() -> new LocalizedText(null, "Almacenamiento"));
    }
}
