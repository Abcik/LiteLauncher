package net.litelauncher.backend.discord;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.platform.OperatingSystem;

import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

/** Talks to the Discord app on this computer: a named pipe on Windows, a socket elsewhere. */
final class DiscordConnection implements Closeable {

    private static final String CLIENT_ID = "1523941265786277978";
    private static final int HANDSHAKE = 0;
    private static final int COMMAND = 1;
    /** Several Discords (stable, beta, ...) take the next free number. */
    private static final int MAX_DISCORDS = 10;

    private final OutputStream output;

    private DiscordConnection(OutputStream output) {
        this.output = output;
    }

    /** Returns null when Discord is not running. */
    static DiscordConnection open() {
        for (int i = 0; i < MAX_DISCORDS; i++) {
            String name = "discord-ipc-" + i;
            DiscordConnection connection = OperatingSystem.isWindows() ? openPipe(name) : openSocket(name);
            if (connection != null) {
                return connection;
            }
        }
        return null;
    }

    private static DiscordConnection openPipe(String name) {
        try {
            RandomAccessFile pipe = new RandomAccessFile("\\\\?\\pipe\\" + name, "rw");
            return shakeHands(new OutputStream() {
                @Override
                public void write(int data) throws IOException {
                    pipe.write(data);
                }

                @Override
                public void write(byte[] data, int offset, int length) throws IOException {
                    pipe.write(data, offset, length);
                }

                @Override
                public void close() throws IOException {
                    pipe.close();
                }
            });
        } catch (IOException _) {
            return null;
        }
    }

    private static DiscordConnection openSocket(String name) {
        return Stream.of(System.getenv("XDG_RUNTIME_DIR"), System.getenv("TMPDIR"),
                        System.getenv("TMP"), System.getenv("TEMP"), "/tmp")
                .filter(Strings::hasText)
                .distinct()
                .map(directory -> Path.of(directory, name))
                .filter(Files::exists)
                .map(DiscordConnection::openSocket)
                .filter(connection -> connection != null)
                .findFirst()
                .orElse(null);
    }

    private static DiscordConnection openSocket(Path socket) {
        try {
            SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
            try {
                channel.connect(UnixDomainSocketAddress.of(socket));
                return shakeHands(Channels.newOutputStream(channel));
            } catch (IOException exception) {
                channel.close();
                return null;
            }
        } catch (IOException _) {
            return null;
        }
    }

    private static DiscordConnection shakeHands(OutputStream output) throws IOException {
        JsonObject hello = new JsonObject();
        hello.put("v", 1);
        hello.put("client_id", CLIENT_ID);
        DiscordConnection connection = new DiscordConnection(output);
        connection.send(HANDSHAKE, hello);
        return connection;
    }

    /** @param activity null to clear it */
    void setActivity(JsonObject activity) throws IOException {
        JsonObject arguments = new JsonObject();
        arguments.put("pid", ProcessHandle.current().pid());
        arguments.put("activity", activity);

        JsonObject command = new JsonObject();
        command.put("cmd", "SET_ACTIVITY");
        command.put("args", arguments);
        command.put("nonce", UUID.randomUUID().toString());
        send(COMMAND, command);
    }

    private void send(int type, JsonObject message) throws IOException {
        byte[] text = Json.compact(message).getBytes(StandardCharsets.UTF_8);
        ByteBuffer frame = ByteBuffer.allocate(8 + text.length)
                .order(ByteOrder.LITTLE_ENDIAN)
                .putInt(type)
                .putInt(text.length)
                .put(text);
        output.write(frame.array()); // At once: a pipe delivers every write as a message of its own.
    }

    @Override
    public void close() throws IOException {
        output.close();
    }
}
