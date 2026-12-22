package net.litelauncher.backend.auth;

import net.litelauncher.backend.common.Strings;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** How the launcher is registered at Microsoft. */
final class MicrosoftOAuth {

    static final String AUTHORIZE_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize";
    static final String TOKEN_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";
    static final String SCOPE = "XboxLive.signin XboxLive.offline_access";
    static final String REDIRECT_PATH = "/litelauncher";

    /** Another application can be used for tests. */
    static final String CLIENT_ID = Strings.first(
            System.getProperty("litelauncher.ms.clientId"),
            System.getenv("LITELAUNCHER_MS_CLIENT_ID"),
            "4e8c6838-e825-4bb5-9e62-05a9210473d5"
    );

    private MicrosoftOAuth() {
    }

    static String encodeQuery(Map<String, String> values) {
        return values.entrySet().stream()
                .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    /** @param query may be null */
    static Map<String, String> decodeQuery(String query) {
        Map<String, String> values = new HashMap<>();
        if (query != null) {
            for (String part : query.split("&")) {
                String[] pair = part.split("=", 2);
                values.put(decode(pair[0]), pair.length > 1 ? decode(pair[1]) : "");
            }
        }
        return values;
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }
}
