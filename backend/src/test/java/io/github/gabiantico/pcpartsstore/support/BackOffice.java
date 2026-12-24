package io.github.gabiantico.pcpartsstore.support;

import java.net.HttpCookie;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/** A browser in the back office: it keeps its cookies, and sends the CSRF token as Angular does. */
public final class BackOffice {

    public static final String USERNAME = "admin";
    public static final String PASSWORD = "only-for-these-tests";
    public static final String SESSION = "/api/v1/admin/session";
    public static final String SESSION_COOKIE = "admin-session";
    public static final String CSRF_COOKIE = "XSRF-TOKEN";

    private static final AtomicInteger ADDRESSES = new AtomicInteger();

    private final Api api;
    private final Map<String, String> cookies = new ConcurrentHashMap<>();

    // An address of its own, so one test's failed sign-ins never count against another's.
    private final String address = "203.0.113." + ADDRESSES.incrementAndGet();

    public BackOffice(Api api) {
        this.api = api;
    }

    /** A browser with the admin already signed in. */
    public static BackOffice signedIn(Api api) {
        var browser = new BackOffice(api);
        browser.get(SESSION);
        var response = browser.signIn(USERNAME, PASSWORD);
        if (response.status() != 200) {
            throw new IllegalStateException("The admin could not sign in: " + response.body());
        }
        return browser;
    }

    public Api.Response signIn(String username, String password) {
        return post(SESSION, "{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password));
    }

    public Api.Response get(String path) {
        return send("GET", path, null, Map.of());
    }

    public Api.Response post(String path, String json) {
        return send("POST", path, json, csrf());
    }

    public Api.Response put(String path, String json) {
        return send("PUT", path, json, csrf());
    }

    public Api.Response delete(String path) {
        return send("DELETE", path, null, csrf());
    }

    /** Posts without the CSRF header, as a page of another site would. */
    public Api.Response forge(String path, String json) {
        return send("POST", path, json, Map.of());
    }

    public String cookie(String name) {
        return cookies.get(name);
    }

    public void setCookie(String name, String value) {
        cookies.put(name, value);
    }

    private Map<String, String> csrf() {
        var token = cookies.get(CSRF_COOKIE);
        return token == null ? Map.of() : Map.of("X-XSRF-TOKEN", token);
    }

    private Api.Response send(String method, String path, String json, Map<String, String> extra) {
        var headers = new LinkedHashMap<>(extra);
        headers.put("X-Forwarded-For", address);
        if (!cookies.isEmpty()) {
            headers.put(
                    "Cookie",
                    cookies.entrySet().stream()
                            .map(cookie -> cookie.getKey() + "=" + cookie.getValue())
                            .collect(Collectors.joining("; ")));
        }
        var response = api.request(method, path, json, headers);
        for (var header : response.raw().headers().allValues("Set-Cookie")) {
            var cookie = HttpCookie.parse(header).getFirst();
            if (cookie.getMaxAge() == 0 || cookie.getValue().isEmpty()) {
                cookies.remove(cookie.getName());
            } else {
                cookies.put(cookie.getName(), cookie.getValue());
            }
        }
        return response;
    }
}
