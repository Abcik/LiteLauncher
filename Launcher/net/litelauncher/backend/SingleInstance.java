package net.litelauncher.backend;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;

/**
 * Keeps one launcher per user. The lock on the open file is what owns the instance; the loopback
 * socket, whose port is written into the same file, only lets a second launcher bring the first one up.
 */
public final class SingleInstance implements AutoCloseable {

    private static final int ACTIVATE = 0x4c4c0101;
    private static final String LOOPBACK = "127.0.0.1";
    private static final Duration STARTUP_TIMEOUT = Duration.ofSeconds(2);
    /* Byte zero is locked, and Windows does not let others read a locked byte. */
    private static final int PORT_POSITION = 1;

    private final FileChannel channel;
    private final ServerSocket server;

    private SingleInstance(FileChannel channel, ServerSocket server) {
        this.channel = channel;
        this.server = server;
    }

    /** Returns null when another launcher is already running; that launcher has been activated then. */
    public static SingleInstance open(Path directory, Runnable onActivate) throws IOException {
        Files.createDirectories(directory);
        FileChannel channel = FileChannel.open(directory.resolve("launcher.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
        try {
            // The other launcher may hold the lock but not listen yet, so try for a while.
            long deadline = System.nanoTime() + STARTUP_TIMEOUT.toNanos();
            while (System.nanoTime() < deadline) {
                if (lock(channel)) {
                    return start(channel, onActivate);
                }
                if (activateRunning(channel)) {
                    channel.close();
                    return null;
                }
                Thread.sleep(25);
            }
            throw new IOException("The running LiteLauncher is not responding.");
        } catch (InterruptedException exception) {
            channel.close();
            Thread.currentThread().interrupt();
            throw new IOException("Unable to open LiteLauncher.", exception);
        } catch (IOException exception) {
            channel.close();
            throw exception;
        }
    }

    private static boolean lock(FileChannel channel) throws IOException {
        try {
            return channel.tryLock(0, 1, false) != null;
        } catch (OverlappingFileLockException _) {
            return false;
        }
    }

    private static SingleInstance start(FileChannel channel, Runnable onActivate) throws IOException {
        ServerSocket server = new ServerSocket();
        try {
            server.bind(new InetSocketAddress(LOOPBACK, 0));
            channel.truncate(0);
            channel.position(PORT_POSITION);
            ByteBuffer port = StandardCharsets.US_ASCII.encode(Integer.toString(server.getLocalPort()));
            while (port.hasRemaining()) {
                channel.write(port);
            }
        } catch (IOException exception) {
            server.close();
            throw exception;
        }

        SingleInstance instance = new SingleInstance(channel, server);
        Thread.ofVirtual().name("launcher-activation").start(() -> instance.listen(onActivate));
        return instance;
    }

    private void listen(Runnable onActivate) {
        while (!server.isClosed()) {
            try (Socket socket = server.accept()) {
                socket.setSoTimeout(500);
                if (new DataInputStream(socket.getInputStream()).readInt() == ACTIVATE) {
                    onActivate.run();
                    new DataOutputStream(socket.getOutputStream()).writeInt(ACTIVATE);
                }
            } catch (IOException _) {
                // A stranger on the port or a closed server; the loop condition tells them apart.
            }
        }
    }

    private static boolean activateRunning(FileChannel channel) {
        try {
            ByteBuffer data = ByteBuffer.allocate(16);
            if (channel.read(data, PORT_POSITION) <= 0) {
                return false;
            }
            int port = Integer.parseInt(StandardCharsets.US_ASCII.decode(data.flip()).toString());
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(LOOPBACK, port), 150);
                socket.setSoTimeout(150);
                new DataOutputStream(socket.getOutputStream()).writeInt(ACTIVATE);
                return new DataInputStream(socket.getInputStream()).readInt() == ACTIVATE;
            }
        } catch (IOException | IllegalArgumentException _) {
            return false;
        }
    }

    @Override
    public void close() {
        try {
            server.close();
            channel.close();
        } catch (IOException _) {
            // The process is ending, the system releases both anyway.
        }
    }
}
