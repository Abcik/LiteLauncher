package net.litelauncher.backend.auth;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * One sign-in in the browser. The browser comes back with a code and waits for a page to show, while
 * the launcher finds out what the code is worth.
 */
final class SignInAttempt {

    private static final int TIMEOUT_MINUTES = 5;

    private final String redirectUri;
    private final String state = UUID.randomUUID().toString();
    private final String codeVerifier = randomText();
    private final CompletableFuture<String> code = new CompletableFuture<>();
    private final CompletableFuture<String> page = new CompletableFuture<>();

    SignInAttempt(String redirectUri) {
        this.redirectUri = redirectUri;
    }

    private static String randomText() {
        byte[] data = new byte[32];
        new SecureRandom().nextBytes(data);
        return base64(data);
    }

    private static String base64(byte[] data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    String redirectUri() {
        return redirectUri;
    }

    String codeVerifier() {
        return codeVerifier;
    }

    URI signInPage() {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("client_id", MicrosoftOAuth.CLIENT_ID);
        query.put("response_type", "code");
        query.put("redirect_uri", redirectUri);
        query.put("scope", MicrosoftOAuth.SCOPE);
        query.put("state", state);
        query.put("code_challenge", codeChallenge());
        query.put("code_challenge_method", "S256");
        query.put("prompt", "select_account");
        return URI.create(MicrosoftOAuth.AUTHORIZE_URL + "?" + MicrosoftOAuth.encodeQuery(query));
    }

    private String codeChallenge() {
        try {
            byte[] verifier = codeVerifier.getBytes(StandardCharsets.US_ASCII);
            return base64(MessageDigest.getInstance("SHA-256").digest(verifier));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception); // Every Java has SHA-256.
        }
    }

    /** Takes what the browser came back with. */
    void accept(Map<String, String> answer) {
        String error = answer.getOrDefault("error", "");
        String received = answer.getOrDefault("code", "");
        if (!state.equals(answer.get("state"))) {
            fail("Microsoft returned an answer to another request.");
        } else if (!error.isBlank() || received.isBlank()) {
            fail("Microsoft returned an error: " + answer.getOrDefault("error_description", error));
        } else {
            code.complete(received);
        }
    }

    void fail(String message) {
        code.completeExceptionally(new IOException(message));
    }

    String waitForCode() throws IOException, InterruptedException {
        return waitFor(code);
    }

    void showPage(String html) {
        page.complete(html);
    }

    String waitForPage() throws IOException, InterruptedException {
        return waitFor(page);
    }

    private static String waitFor(CompletableFuture<String> future) throws IOException, InterruptedException {
        try {
            return future.get(TIMEOUT_MINUTES, TimeUnit.MINUTES);
        } catch (ExecutionException exception) {
            throw new IOException(exception.getCause().getMessage(), exception);
        } catch (TimeoutException exception) {
            throw new IOException("Microsoft sign-in timed out.", exception);
        }
    }
}
