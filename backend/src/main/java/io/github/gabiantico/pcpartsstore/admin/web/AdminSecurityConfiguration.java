package io.github.gabiantico.pcpartsstore.admin.web;

import io.github.gabiantico.pcpartsstore.shared.application.ForbiddenException;
import io.github.gabiantico.pcpartsstore.shared.application.UnauthorizedException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Who may call what (D-022): the back office needs the admin's session; everything else is the public store, which
 * has no accounts and keeps no session.
 */
@Configuration(proxyBeanMethods = false)
class AdminSecurityConfiguration {

    static final String ADMIN_ROLE = "ADMIN";
    static final String ADMIN_PATHS = "/api/v1/admin/**";
    static final String SESSION_PATH = "/api/v1/admin/session";

    @Bean
    @Order(1)
    SecurityFilterChain backOffice(
            HttpSecurity http,
            SecurityContextRepository sessions,
            CsrfTokenRepository csrfTokens,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) {
        return http.securityMatcher(ADMIN_PATHS)
                .authorizeHttpRequests(requests -> requests.requestMatchers(HttpMethod.POST, SESSION_PATH)
                        .permitAll()
                        .requestMatchers(HttpMethod.DELETE, SESSION_PATH)
                        .permitAll()
                        .anyRequest()
                        .hasRole(ADMIN_ROLE))
                .securityContext(context -> context.securityContextRepository(sessions))
                // The token travels in a cookie the page reads and sends back as a header (Angular does it by itself).
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens))
                // A refused request is not kept to be replayed: an anonymous caller never opens a session.
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // The same problem details as the rest of the API (D-013), written by its exception handler.
                .exceptionHandling(handling -> handling.authenticationEntryPoint((request, response, exception) ->
                                errors.resolveException(request, response, null, new SignInRequiredException()))
                        .accessDeniedHandler((request, response, exception) ->
                                errors.resolveException(request, response, null, new RequestRefusedException())))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain store(HttpSecurity http) {
        return http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Nothing to forge: no request to the public store is authenticated by a cookie.
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // Each response says how it may be cached.
                .headers(headers -> headers.cacheControl(HeadersConfigurer.CacheControlConfig::disable))
                .build();
    }

    @Bean
    SecurityContextRepository adminSessions() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokens(@Value("${server.servlet.session.cookie.secure}") boolean secure) {
        var tokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        // For the whole site: the back office's pages are outside /api, and read it.
        tokens.setCookiePath("/");
        tokens.setCookieCustomizer(cookie -> cookie.secure(secure).sameSite("Strict"));
        return tokens;
    }

    static final class SignInRequiredException extends UnauthorizedException {
        SignInRequiredException() {
            super("admin.sign_in_required", "Sign in to the back office first.");
        }
    }

    /** A missing or old CSRF token: the only way a request here is refused once signed in, with a single role. */
    static final class RequestRefusedException extends ForbiddenException {
        RequestRefusedException() {
            super("admin.csrf", "The X-XSRF-TOKEN header is missing or old: send the XSRF-TOKEN cookie's value.");
        }
    }
}
