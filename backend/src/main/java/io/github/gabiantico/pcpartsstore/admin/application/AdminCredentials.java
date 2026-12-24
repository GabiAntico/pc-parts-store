package io.github.gabiantico.pcpartsstore.admin.application;

/** The one admin of the back office (D-022). */
public interface AdminCredentials {

    /** Whether there is an admin: without a password in the environment, nobody can sign in. */
    boolean isConfigured();

    /** Whether these are the admin's, in a time that does not tell which one was wrong. */
    boolean match(String username, String password);
}
