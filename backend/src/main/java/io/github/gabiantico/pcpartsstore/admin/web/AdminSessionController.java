package io.github.gabiantico.pcpartsstore.admin.web;

import io.github.gabiantico.pcpartsstore.admin.application.AdminSignIn;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(AdminSecurityConfiguration.SESSION_PATH)
@Tag(name = "Back office")
class AdminSessionController {

    private final AdminSignIn admin;
    private final SecurityContextRepository sessions;
    private final CsrfTokenRepository csrfTokens;

    AdminSessionController(AdminSignIn admin, SecurityContextRepository sessions, CsrfTokenRepository csrfTokens) {
        this.admin = admin;
        this.sessions = sessions;
        this.csrfTokens = csrfTokens;
    }

    @GetMapping
    @Operation(
            summary = "Who is signed in to the back office",
            description = "401 admin.sign_in_required when nobody is. Either way it sets the XSRF-TOKEN cookie, whose"
                    + " value every POST and DELETE of the back office sends back in the X-XSRF-TOKEN header.")
    SessionResponse current(Principal principal) {
        return new SessionResponse(principal.getName());
    }

    @PostMapping
    @Operation(
            summary = "Signs the admin in",
            description = "Opens a session, kept in an HttpOnly cookie. Wrong credentials are 401"
                    + " admin.invalid_credentials; after 5 failures in 5 minutes from one address, 429"
                    + " admin.too_many_attempts. Without an admin password the back office is off: 503"
                    + " admin.not_configured.")
    SessionResponse signIn(
            @Valid @RequestBody SignInRequest credentials, HttpServletRequest request, HttpServletResponse response) {
        admin.signIn(credentials.username(), credentials.password(), request.getRemoteAddr());
        if (request.getSession(false) != null) {
            // A session id from before the sign-in, perhaps planted by someone else, is worth nothing after it.
            request.changeSessionId();
        }
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                credentials.username(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + AdminSecurityConfiguration.ADMIN_ROLE))));
        SecurityContextHolder.setContext(context);
        sessions.saveContext(context, request, response);
        renewCsrfToken(request, response);
        return new SessionResponse(credentials.username());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Signs the admin out", description = "Ends the session. Without one, it does nothing.")
    void signOut(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler()
                .logout(request, response, SecurityContextHolder.getContext().getAuthentication());
        renewCsrfToken(request, response);
    }

    /** A token seen before a sign-in or a sign-out is not good after it. */
    private void renewCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
    }

    record SignInRequest(
            @NotBlank @Size(max = 100) String username,
            @NotBlank @Size(max = 200) String password) {

        /** Keeps the password out of logs and error messages. */
        @Override
        public String toString() {
            return "SignInRequest[username=" + username + "]";
        }
    }

    record SessionResponse(String username) {}
}
