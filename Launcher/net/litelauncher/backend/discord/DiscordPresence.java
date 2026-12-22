package net.litelauncher.backend.discord;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.Links;
import net.litelauncher.common.AppInfo;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * "Playing LiteLauncher" in Discord. All work is done by one background thread, because Discord may
 * answer slowly or not at all.
 */
public final class DiscordPresence {

    private static final int REPEAT_SECONDS = 15;
    private static final int CLOSE_TIMEOUT_MILLIS = 2000;
    private static final int MAX_DETAILS = 128;

    private final BlockingQueue<Runnable> tasks = new LinkedBlockingQueue<>();
    private final Map<ProcessHandle, String> games = new LinkedHashMap<>();
    private final Thread worker = Thread.ofVirtual().name("discord").start(this::work);
    private DiscordConnection connection;
    private volatile boolean closed;

    public void showLauncher() {
        tasks.add(this::publish);
    }

    public void showGame(ProcessHandle game, String title) {
        tasks.add(() -> {
            games.put(game, title);
            publish();
        });
    }

    public void hideGame(ProcessHandle game) {
        tasks.add(() -> {
            games.remove(game);
            publish();
        });
    }

    /** Waits a little for the status to disappear, otherwise Discord would keep it for a while. */
    public void close() {
        closed = true;
        tasks.add(() -> send(null));
        try {
            worker.join(CLOSE_TIMEOUT_MILLIS);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    private void work() {
        try {
            while (!closed || !tasks.isEmpty()) {
                Runnable task = tasks.poll(REPEAT_SECONDS, TimeUnit.SECONDS);
                if (task != null) {
                    task.run();
                } else {
                    publish(); // Discord may have been started after the launcher.
                }
            }
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        } finally {
            disconnect();
        }
    }

    /** Shows the game started last, or the launcher itself. */
    private void publish() {
        games.keySet().removeIf(game -> !game.isAlive());
        String details = AppInfo.NAME;
        for (String title : games.values()) {
            details = title;
        }

        JsonObject assets = new JsonObject();
        assets.put("large_image", "litelauncher");
        assets.put("large_text", AppInfo.NAME);
        assets.put("large_url", Links.WEBSITE);
        JsonObject activity = new JsonObject();
        activity.put("details", details.substring(0, Math.min(details.length(), MAX_DETAILS)));
        activity.put("assets", assets);
        send(activity);
    }

    private void send(JsonObject activity) {
        if (connection == null) {
            connection = DiscordConnection.open();
        }
        if (connection == null) {
            return;
        }
        try {
            connection.setActivity(activity);
        } catch (IOException _) {
            disconnect();
        }
    }

    private void disconnect() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (IOException _) {
            // Discord is gone, there is nothing left to close.
        }
        connection = null;
    }
}
