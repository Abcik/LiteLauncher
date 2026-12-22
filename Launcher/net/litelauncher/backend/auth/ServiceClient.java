package net.litelauncher.backend.auth;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;

import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/** Requests to the JSON services of Microsoft, Xbox and Minecraft. */
final class ServiceClient {

    private static final int TIMEOUT_SECONDS = 20;
    private static final int MAX_LOGGED_BODY = 500;

    private ServiceClient() {
    }

    static HttpRequest.Builder request(String url) {
        return Http.request(url, TIMEOUT_SECONDS).header("Accept", "application/json");
    }

    static HttpRequest.Builder request(String url, String token) {
        return request(url).header("Authorization", "Bearer " + token);
    }

    static HttpRequest.BodyPublisher body(JsonObject json) {
        return HttpRequest.BodyPublishers.ofString(Json.compact(json));
    }

    static JsonObject post(String url, JsonObject payload) throws IOException, InterruptedException {
        return send(request(url).header("Content-Type", "application/json").POST(body(payload)));
    }

    /** Returns an empty object for an empty answer. */
    static JsonObject send(HttpRequest.Builder builder) throws IOException, InterruptedException {
        HttpRequest request = builder.build();
        HttpResponse<String> response =
                Http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        String body = response.body();
        if (!Http.successful(response)) {
            throw error(request, response.statusCode(), body);
        }
        return body.isBlank() ? new JsonObject() : Json.parse(body);
    }

    private static ServiceException error(HttpRequest request, int status, String body) {
        String error = "";
        String details = body.substring(0, Math.min(body.length(), MAX_LOGGED_BODY));
        try {
            JsonObject json = Json.parse(body);
            // Xbox services answer with a number instead of a name.
            error = json.has("XErr") ? Long.toString(json.getLong("XErr")) : json.getString("error", "");
            details = Strings.first(json.getString("error_description"), json.getString("errorMessage"),
                    json.getString("message"), error);
        } catch (IOException _) {
            // Not JSON, then show it as it is.
        }
        String message = request.method() + " " + request.uri() + " failed: HTTP " + status + " " + details;
        return new ServiceException(message, status, error);
    }
}
