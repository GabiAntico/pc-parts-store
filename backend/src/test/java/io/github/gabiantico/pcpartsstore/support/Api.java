package io.github.gabiantico.pcpartsstore.support;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.core.env.Environment;

/** Calls the running API over HTTP, as a client would. */
@TestComponent
public class Api {

    private final HttpClient http = HttpClient.newHttpClient();

    private final Environment environment;

    Api(Environment environment) {
        this.environment = environment;
    }

    public Response get(String path) {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port() + path))
                .header("Accept", "application/json")
                .build();
        try {
            return new Response(http.send(request, HttpResponse.BodyHandlers.ofString()));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    /** Read on each call: the server gets its random port after this bean is created. */
    private int port() {
        return environment.getRequiredProperty("local.server.port", Integer.class);
    }

    public record Response(HttpResponse<String> raw) {

        public int status() {
            return raw.statusCode();
        }

        public String body() {
            return raw.body();
        }

        public String contentType() {
            return raw.headers().firstValue("Content-Type").orElse("");
        }

        /** A value from the JSON body, such as {@code json("$.items[0].slug")}. */
        public <T> T json(String path) {
            return JsonPath.read(raw.body(), path);
        }
    }
}
