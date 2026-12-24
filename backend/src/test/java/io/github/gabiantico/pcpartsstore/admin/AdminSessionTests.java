package io.github.gabiantico.pcpartsstore.admin;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gabiantico.pcpartsstore.support.Api;
import io.github.gabiantico.pcpartsstore.support.BackOffice;
import io.github.gabiantico.pcpartsstore.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The back office's sign-in, as a browser goes through it (D-022). */
@IntegrationTest
class AdminSessionTests {

    @Autowired
    private Api api;

    @Test
    void nobody_is_signed_in_at_first() {
        var browser = new BackOffice(api);

        var response = browser.get(BackOffice.SESSION);

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.contentType()).startsWith("application/problem+json");
        assertThat(response.<String>json("$.code")).isEqualTo("admin.sign_in_required");
        // The token to sign in with comes along; a session does not, until someone signs in.
        assertThat(browser.cookie(BackOffice.CSRF_COOKIE)).isNotBlank();
        assertThat(browser.cookie(BackOffice.SESSION_COOKIE)).isNull();
    }

    @Test
    void every_other_path_of_the_back_office_needs_the_session_even_one_that_does_not_exist() {
        assertThat(api.get("/api/v1/admin/anything").<String>json("$.code")).isEqualTo("admin.sign_in_required");
        assertThat(BackOffice.signedIn(api).get("/api/v1/admin/anything").status())
                .isEqualTo(404);
    }

    @Test
    void the_admin_signs_in_and_out() {
        var browser = new BackOffice(api);
        browser.get(BackOffice.SESSION);

        var signedIn = browser.signIn(BackOffice.USERNAME, BackOffice.PASSWORD);

        assertThat(signedIn.status()).isEqualTo(200);
        assertThat(signedIn.<String>json("$.username")).isEqualTo("admin");
        assertThat(signedIn.header("Cache-Control")).contains("no-store");
        assertThat(browser.get(BackOffice.SESSION).<String>json("$.username")).isEqualTo("admin");

        var session = browser.cookie(BackOffice.SESSION_COOKIE);
        assertThat(browser.delete(BackOffice.SESSION).status()).isEqualTo(204);
        // Ended in the store, not only forgotten by the browser.
        browser.setCookie(BackOffice.SESSION_COOKIE, session);
        assertThat(browser.get(BackOffice.SESSION).status()).isEqualTo(401);
        assertThat(browser.delete(BackOffice.SESSION).status()).isEqualTo(204);
    }

    @Test
    void the_session_cookie_is_out_of_reach_of_scripts_and_other_sites() {
        var browser = new BackOffice(api);
        browser.get(BackOffice.SESSION);

        var cookies = browser.signIn(BackOffice.USERNAME, BackOffice.PASSWORD)
                .raw()
                .headers()
                .allValues("Set-Cookie");

        assertThat(cookies)
                .filteredOn(cookie -> cookie.startsWith(BackOffice.SESSION_COOKIE + "="))
                .singleElement()
                .asString()
                .contains("Path=/api/v1/admin", "Secure", "HttpOnly", "SameSite=Strict");
        assertThat(cookies)
                .filteredOn(cookie -> cookie.startsWith(BackOffice.CSRF_COOKIE + "="))
                .last()
                .asString()
                .contains("Path=/;", "Secure", "SameSite=Strict")
                .doesNotContain("HttpOnly");
    }

    @Test
    void a_session_and_a_token_from_before_the_sign_in_are_worth_nothing_after_it() {
        var browser = BackOffice.signedIn(api);
        var session = browser.cookie(BackOffice.SESSION_COOKIE);
        var token = browser.cookie(BackOffice.CSRF_COOKIE);

        assertThat(browser.signIn(BackOffice.USERNAME, BackOffice.PASSWORD).status())
                .isEqualTo(200);

        assertThat(browser.cookie(BackOffice.CSRF_COOKIE)).isNotEqualTo(token);
        assertThat(browser.cookie(BackOffice.SESSION_COOKIE)).isNotEqualTo(session);
        browser.setCookie(BackOffice.SESSION_COOKIE, session);
        assertThat(browser.get(BackOffice.SESSION).status()).isEqualTo(401);
    }

    @Test
    void wrong_credentials_are_refused_without_saying_which_one() {
        var browser = new BackOffice(api);
        browser.get(BackOffice.SESSION);

        var password = browser.signIn(BackOffice.USERNAME, "wrong");
        var username = browser.signIn("someone", BackOffice.PASSWORD);

        assertThat(password.status()).isEqualTo(401);
        assertThat(password.<String>json("$.code")).isEqualTo("admin.invalid_credentials");
        assertThat(username.body()).isEqualTo(password.body());
        assertThat(browser.get(BackOffice.SESSION).status()).isEqualTo(401);
    }

    @Test
    void a_request_without_the_csrf_token_is_refused() {
        var browser = BackOffice.signedIn(api);

        var forged = browser.forge(BackOffice.SESSION, "{\"username\": \"admin\", \"password\": \"x\"}");

        assertThat(forged.status()).isEqualTo(403);
        assertThat(forged.<String>json("$.code")).isEqualTo("admin.csrf");
    }

    @Test
    void after_five_failures_an_address_waits_even_with_the_right_password() {
        var browser = new BackOffice(api);
        browser.get(BackOffice.SESSION);
        for (var guess = 0; guess < 5; guess++) {
            assertThat(browser.signIn(BackOffice.USERNAME, "guess-" + guess).status())
                    .isEqualTo(401);
        }

        var refused = browser.signIn(BackOffice.USERNAME, BackOffice.PASSWORD);

        assertThat(refused.status()).isEqualTo(429);
        assertThat(refused.<String>json("$.code")).isEqualTo("admin.too_many_attempts");
        assertThat(Integer.parseInt(refused.header("Retry-After"))).isBetween(1, 300);
        // Another address is not affected.
        assertThat(BackOffice.signedIn(api).get(BackOffice.SESSION).status()).isEqualTo(200);
    }

    @Test
    void signing_in_forgets_the_failures_before_it() {
        var browser = new BackOffice(api);
        browser.get(BackOffice.SESSION);
        for (var round = 0; round < 2; round++) {
            for (var guess = 0; guess < 4; guess++) {
                assertThat(browser.signIn(BackOffice.USERNAME, "typo").status()).isEqualTo(401);
            }
            assertThat(browser.signIn(BackOffice.USERNAME, BackOffice.PASSWORD).status())
                    .isEqualTo(200);
        }
    }

    @Test
    void the_public_store_asks_for_nothing_and_keeps_no_session() {
        var products = api.get("/api/v1/products");

        assertThat(products.status()).isEqualTo(200);
        assertThat(products.raw().headers().allValues("Set-Cookie")).isEmpty();
        assertThat(api.get("/actuator/health").status()).isEqualTo(200);
    }
}
