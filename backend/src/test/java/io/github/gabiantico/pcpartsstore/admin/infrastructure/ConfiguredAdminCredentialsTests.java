package io.github.gabiantico.pcpartsstore.admin.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfiguredAdminCredentialsTests {

    private static final String PASSWORD = "a-long-password";

    @Test
    void match_only_both_the_username_and_the_password() {
        var credentials = new ConfiguredAdminCredentials(new AdminProperties("ada", PASSWORD));

        assertThat(credentials.isConfigured()).isTrue();
        assertThat(credentials.match("ada", PASSWORD)).isTrue();
        assertThat(credentials.match("ada", "another-password")).isFalse();
        assertThat(credentials.match("Ada", PASSWORD)).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void without_a_password_nobody_matches(String password) {
        var credentials = new ConfiguredAdminCredentials(new AdminProperties("admin", password));

        assertThat(credentials.isConfigured()).isFalse();
        assertThat(credentials.match("admin", "")).isFalse();
    }

    @Test
    void a_short_password_stops_the_store_from_starting() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AdminProperties("admin", "elevenchars"))
                .withMessageContaining("at least 12")
                .withMessageNotContaining("elevenchars");
    }

    @Test
    void the_password_is_never_shown() {
        assertThat(new AdminProperties("admin", PASSWORD).toString())
                .contains("(set)")
                .doesNotContain(PASSWORD);
    }
}
