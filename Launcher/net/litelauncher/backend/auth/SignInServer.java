package net.litelauncher.backend.auth;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.litelauncher.backend.LauncherLog;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

/** A tiny web server on this computer: Microsoft sends the browser there after the sign-in. */
final class SignInServer {

    private final SignInPages pages;
    private HttpServer server;
    private SignInAttempt attempt;

    SignInServer(SignInPages pages) {
        this.pages = pages;
    }

    synchronized void open() throws IOException {
        if (server == null) {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext(MicrosoftOAuth.REDIRECT_PATH, this::handle);
            server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            server.start();
        }
    }

    synchronized void close() {
        if (attempt != null) {
            attempt.fail("Microsoft sign-in was cancelled.");
            attempt = null;
        }
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    synchronized SignInAttempt begin() throws IOException {
        if (server == null || attempt != null) {
            throw new IOException("Microsoft sign-in is closed or already running.");
        }
        int port = server.getAddress().getPort();
        attempt = new SignInAttempt("http://localhost:" + port + MicrosoftOAuth.REDIRECT_PATH);
        return attempt;
    }

    synchronized void finish(SignInAttempt finished) {
        if (attempt == finished) {
            attempt = null;
        }
    }

    private synchronized SignInAttempt attempt() {
        return attempt;
    }

    private void handle(HttpExchange exchange) throws IOException {
        SignInAttempt current = attempt();
        String html = pages.errorHtml();
        if (current != null) {
            try {
                current.accept(MicrosoftOAuth.decodeQuery(exchange.getRequestURI().getRawQuery()));
                html = current.waitForPage();
            } catch (IOException | InterruptedException exception) {
                LauncherLog.error("Unable to answer the browser.", exception);
            }
        }

        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        try (exchange) {
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }
}
