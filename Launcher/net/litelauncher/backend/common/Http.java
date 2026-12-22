package net.litelauncher.backend.common;

import com.grack.nanojson.JsonObject;
import net.litelauncher.common.AppInfo;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** The launcher's only HTTP client and the few request shapes it needs. */
public final class Http {

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .build();

    private Http() {
    }

    /** A request with the launcher's User-Agent; finish it with a method and pass it to {@link #send}. */
    public static HttpRequest.Builder request(String url, int timeoutSeconds) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("User-Agent", AppInfo.NAME + "/" + AppInfo.VERSION);
    }

    public static <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> body)
            throws IOException, InterruptedException {
        return CLIENT.send(request, body);
    }

    public static String getText(String url, int timeoutSeconds) throws IOException, InterruptedException {
        return getText(request(url, timeoutSeconds).build());
    }

    public static String getText(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        requireSuccess(response);
        return response.body();
    }

    public static JsonObject getJson(String url, int timeoutSeconds) throws IOException, InterruptedException {
        return Json.parse(getText(url, timeoutSeconds));
    }

    public static boolean successful(HttpResponse<?> response) {
        return response.statusCode() >= 200 && response.statusCode() < 300;
    }

    public static void requireSuccess(HttpResponse<?> response) throws IOException {
        if (!successful(response)) {
            throw new IOException("HTTP " + response.statusCode() + " for " + response.uri());
        }
    }

    /** Escapes text for use as one segment of a URL path. */
    public static String pathSegment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
