package io.github.gabiantico.pcpartsstore.support;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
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
        return send(HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .GET());
    }

    /** As a browser set to these languages, such as {@code es-AR,es;q=0.9}. */
    public Response get(String path, String acceptLanguage) {
        return request("GET", path, null, Map.of("Accept-Language", acceptLanguage));
    }

    /** Puts {@code json} as the body. */
    public Response put(String path, String json) {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json)));
    }

    /** Posts {@code json} as the body. */
    public Response post(String path, String json) {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)));
    }

    /** Posts {@code json} as the body, with {@code headers}. */
    public Response post(String path, String json, Map<String, String> headers) {
        var request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        headers.forEach(request::header);
        return send(request);
    }

    /** Any request, with {@code headers} and, unless null, {@code json} as the body. */
    public Response request(String method, String path, String json, Map<String, String> headers) {
        var request = HttpRequest.newBuilder(uri(path)).header("Accept", "application/json");
        if (json == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(json));
        }
        headers.forEach(request::header);
        return send(request);
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port() + path);
    }

    private Response send(HttpRequest.Builder builder) {
        var request = builder.build();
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

        public String header(String name) {
            return raw.headers().firstValue(name).orElse("");
        }

        /** A value from the JSON body, such as {@code json("$.items[0].slug")}. */
        public <T> T json(String path) {
            return JsonPath.read(raw.body(), path);
        }
    }
}
