package net.litelauncher.backend.auth;

import net.litelauncher.backend.LauncherLog;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * The player's account during a launch. The token is renewed in the background while the game files
 * are being checked, and nobody else may touch it until the game has started.
 *
 * Problems with the account never stop a launch: the game starts offline then.
 */
public final class LaunchSession implements AutoCloseable {

    /** Usually the token is ready long before the files are. */
    private static final int WAIT_SECONDS = 15;

    private final Profile profile;
    private final CompletableFuture<MicrosoftSession> ready = new CompletableFuture<>();
    private AccountLock lock;
    private boolean online;
    private boolean closed;

    private LaunchSession(Profile profile) {
        this.profile = profile;
    }

    static LaunchSession open(Profile profile, MicrosoftSessions sessions) {
        LaunchSession launch = new LaunchSession(profile);
        if (profile instanceof MicrosoftProfile microsoft) {
            Thread.ofVirtual().name("launch-session").start(() -> launch.prepare(microsoft, sessions));
        }
        return launch;
    }

    private void prepare(MicrosoftProfile microsoft, MicrosoftSessions sessions) {
        try {
            AccountLock acquired = AccountLock.acquire(microsoft);
            if (keep(acquired)) {
                ready.complete(sessions.getFresh(microsoft, acquired));
            }
        } catch (IOException | InterruptedException | RuntimeException exception) {
            ready.completeExceptionally(exception);
        } finally {
            releaseIfClosed();
        }
    }

    private synchronized boolean keep(AccountLock acquired) {
        lock = acquired;
        return !closed;
    }

    /** Waits for the token if it is not ready yet. */
    public LaunchAccount account() throws InterruptedException {
        if (profile instanceof MicrosoftProfile microsoft) {
            try {
                MicrosoftSession session = ready.get(WAIT_SECONDS, TimeUnit.SECONDS);
                // Downloads may have taken longer than the token had to live.
                if (session.isValidFor(MicrosoftSessions.MIN_LIFETIME)) {
                    online = true;
                    LauncherLog.info("The Microsoft session is ready.");
                    return LaunchAccount.online(microsoft, session);
                }
                LauncherLog.info("The Minecraft token has expired, starting offline.");
            } catch (TimeoutException _) {
                LauncherLog.info("The Microsoft session is not ready in time, starting offline.");
            } catch (ExecutionException exception) {
                LauncherLog.error("Unable to prepare the Microsoft session, starting offline.", exception.getCause());
            }
        }
        return LaunchAccount.offline(profile);
    }

    public synchronized void gameStarted(ProcessHandle process) {
        if (!online) {
            return;
        }
        try {
            lock.gameStarted(process);
        } catch (IOException exception) {
            LauncherLog.error("Unable to remember the running game.", exception);
        }
    }

    /** While the token is being renewed the lock stays, and the renewing thread releases it later. */
    @Override
    public synchronized void close() {
        closed = true;
        if (ready.isDone()) {
            release();
        }
    }

    private synchronized void releaseIfClosed() {
        ready.cancel(false); // Does nothing when there is a result.
        if (closed) {
            release();
        }
    }

    private void release() {
        if (lock != null) {
            lock.close();
            lock = null;
        }
    }
}
