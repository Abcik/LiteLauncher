package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.TaskMonitor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Lets versions before 1.0 join servers. They ask for permission at an address that is long gone,
 * so a copy of the client is made with the address that replaced it.
 */
final class ClientPatcher {

    /** The new address appeared in 1.0. */
    private static final long NEW_ADDRESS_TIME = Instant.parse("2011-11-17T22:00:00Z").toEpochMilli();
    private static final String OLD_ADDRESS = "http://www.minecraft.net/game/joinserver.jsp";
    private static final String NEW_ADDRESS = "http://session.minecraft.net/game/joinserver.jsp";

    /** Increase it when patching changes, and old copies will be made again. */
    private static final int PATCHER_VERSION = 3;
    private static final String SUFFIX = "-litelauncher-patched";

    private final ClientJar client;
    private final Path patched;
    private final Path metadata;
    private final TaskMonitor monitor;

    ClientPatcher(ClientJar client, TaskMonitor monitor) {
        this.client = client;
        this.patched = sibling(client.file(), ".jar");
        this.metadata = sibling(client.file(), ".json");
        this.monitor = monitor;
    }

    static boolean isNeeded(GameVersion version) {
        if (version.clientReleaseTime() > 0) {
            return version.clientReleaseTime() < NEW_ADDRESS_TIME;
        }
        return version.clientType().equals("old_alpha") || version.clientType().equals("old_beta");
    }

    private static Path sibling(Path jar, String extension) {
        String name = jar.getFileName().toString().replaceFirst("\\.jar$", "");
        return jar.resolveSibling(name + SUFFIX + extension);
    }

    /** Returns the jar to launch: the patched copy, or the original when it does not have the old address. */
    Path patch() throws IOException {
        String originalSha1 = client.sha1();
        if (originalSha1.isEmpty()) {
            originalSha1 = FileUtils.sha1(client.file(), monitor);
        }
        if (isUpToDate(originalSha1)) {
            LauncherLog.info("Client is already patched: " + patched);
            return patched;
        }

        Path temp = patched.resolveSibling(patched.getFileName() + ".tmp");
        try {
            if (!copyPatched(client.file(), temp)) {
                LauncherLog.info("There is nothing to patch in " + client.file());
                return client.file();
            }
            FileUtils.moveReplacing(temp, patched);
        } finally {
            FileUtils.deleteQuietly(temp);
        }

        JsonObject json = new JsonObject();
        json.put("patcherVersion", PATCHER_VERSION);
        json.put("originalSha1", originalSha1);
        json.put("patchedSha1", FileUtils.sha1(patched, monitor));
        Json.write(metadata, json);
        LauncherLog.info("Client patched: " + patched);
        return patched;
    }

    private boolean isUpToDate(String originalSha1) {
        if (!Files.isRegularFile(patched) || !Files.isRegularFile(metadata)) {
            return false;
        }
        try {
            JsonObject json = Json.read(metadata);
            return json.getInt("patcherVersion", 0) == PATCHER_VERSION
                    && originalSha1.equalsIgnoreCase(json.getString("originalSha1"))
                    && FileUtils.sha1(patched, monitor).equalsIgnoreCase(json.getString("patchedSha1"));
        } catch (IOException exception) {
            LauncherLog.error("Unable to check the patched client.", exception);
            return false;
        }
    }

    /** Returns false when no class has the old address. */
    private boolean copyPatched(Path source, Path target) throws IOException {
        boolean changed = false;
        try (ZipInputStream input = new ZipInputStream(Files.newInputStream(source));
             ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(target))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                monitor.checkCancelled();
                if (isSignature(entry.getName())) {
                    continue; // Java refuses to load changed classes from a signed jar.
                }

                byte[] data = input.readAllBytes();
                if (entry.getName().endsWith(".class")) {
                    byte[] patchedClass = patchClass(data);
                    changed |= patchedClass != data;
                    data = patchedClass;
                }
                ZipEntry copy = new ZipEntry(entry.getName());
                if (entry.getTime() >= 0) {
                    copy.setTime(entry.getTime());
                }
                output.putNextEntry(copy);
                output.write(data);
                output.closeEntry();
            }
        }
        return changed;
    }

    private static boolean isSignature(String name) {
        return name.toUpperCase(Locale.ROOT).matches("META-INF/.*\\.(SF|DSA|RSA|EC)");
    }

    /**
     * Replaces the address among the constants of a class. The rest of the class refers to constants
     * by number, so their length may change freely.
     *
     * @return the same array when there was nothing to replace
     */
    private static byte[] patchClass(byte[] data) throws IOException {
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(data));
        ByteArrayOutputStream result = new ByteArrayOutputStream(data.length + 64);
        DataOutputStream output = new DataOutputStream(result);
        boolean changed = false;

        output.write(input.readNBytes(8)); // Signature and class version
        int count = input.readUnsignedShort();
        output.writeShort(count);
        for (int i = 1; i < count; i++) {
            int tag = input.readUnsignedByte();
            output.writeByte(tag);
            switch (tag) {
                case 1 -> { // Text
                    String text = input.readUTF();
                    String replaced = text.replace(OLD_ADDRESS, NEW_ADDRESS);
                    changed |= !replaced.equals(text);
                    output.writeUTF(replaced);
                }
                case 5, 6 -> { // Long and double take two numbers.
                    output.write(input.readNBytes(8));
                    i++;
                }
                case 3, 4, 9, 10, 11, 12, 17, 18 -> output.write(input.readNBytes(4));
                case 7, 8, 16, 19, 20 -> output.write(input.readNBytes(2));
                case 15 -> output.write(input.readNBytes(3));
                default -> throw new IOException("Unknown constant in a class: " + tag);
            }
        }
        input.transferTo(output);
        return changed ? result.toByteArray() : data;
    }
}
