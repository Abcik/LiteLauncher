package net.litelauncher.backend.auth;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

/**
 * The right to change tokens of one Microsoft account.
 *
 * A new Minecraft token kills the previous one, and the game cannot get another. So the launcher
 * also remembers which games use the account, in a file: a game may outlive the launcher.
 */
final class AccountLock implements AutoCloseable {

    /** Not a ReentrantLock, because a launch takes the lock in one thread and releases it in another. */
    private static final Map<String, Semaphore> LOCKS = new ConcurrentHashMap<>();

    private final Semaphore semaphore;
    private final Path gamesFile;

    private AccountLock(MicrosoftProfile profile, Semaphore semaphore) {
        this.semaphore = semaphore;
        this.gamesFile = LauncherPaths.authDirectory().resolve("locks").resolve(profile.uuid() + ".lock.games.json");
    }

    static AccountLock acquire(MicrosoftProfile profile) throws InterruptedException {
        Semaphore semaphore = semaphore(profile);
        semaphore.acquire();
        return new AccountLock(profile, semaphore);
    }

    /** Returns null when the account is busy. */
    static AccountLock tryAcquire(MicrosoftProfile profile) {
        Semaphore semaphore = semaphore(profile);
        return semaphore.tryAcquire() ? new AccountLock(profile, semaphore) : null;
    }

    private static Semaphore semaphore(MicrosoftProfile profile) {
        return LOCKS.computeIfAbsent(profile.id(), _ -> new Semaphore(1, true));
    }

    /** Fails when it cannot be found out: it is better not to touch the token then. */
    boolean isGameRunning() throws IOException {
        return !runningGames().isEmpty();
    }

    void gameStarted(ProcessHandle process) throws IOException {
        JsonObject game = new JsonObject();
        game.put("pid", process.pid());
        game.put("startedAt", startTime(process));

        JsonArray games = runningGames();
        games.add(game);
        JsonObject root = new JsonObject();
        root.put("games", games);
        Json.write(gamesFile, root);
    }

    private JsonArray runningGames() throws IOException {
        JsonArray running = new JsonArray();
        if (Files.exists(gamesFile)) {
            for (JsonObject game : Json.objects(Json.read(gamesFile).getArray("games"))) {
                if (isRunning(game)) {
                    running.add(game);
                }
            }
        }
        return running;
    }

    /** The system gives ids of finished processes to new ones, only the start time tells them apart. */
    private static boolean isRunning(JsonObject game) {
        ProcessHandle process = ProcessHandle.of(game.getLong("pid", -1)).orElse(null);
        if (process == null || !process.isAlive()) {
            return false;
        }
        String expected = game.getString("startedAt", "");
        String actual = startTime(process);
        return expected.isEmpty() || actual.isEmpty() || expected.equals(actual);
    }

    private static String startTime(ProcessHandle process) {
        return process.info().startInstant().map(Instant::toString).orElse("");
    }

    @Override
    public void close() {
        semaphore.release();
    }
}
