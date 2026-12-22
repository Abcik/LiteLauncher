package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.auth.LaunchAccount;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.backend.platform.OperatingSystem;
import net.litelauncher.common.AppInfo;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Builds the command that starts the game. */
final class GameCommand {

    private static final String LIBRARY_PATH = "-Djava.library.path=";
    private static final String IGNORE_LIST = "-DignoreList=";
    private static final List<String> SERVICE_HOSTS = List.of(
            "minecraft.api.auth.host",
            "minecraft.api.account.host",
            "minecraft.api.session.host",
            "minecraft.api.services.host"
    );

    private final GameVersion version;
    private final LaunchSettings settings;
    private final LaunchAccount account;
    private final Path clientJar;
    private final boolean elyBy;
    private final Map<String, String> variables = new HashMap<>();
    private final List<String> command = new ArrayList<>();

    /**
     * @param libraries the classpath without the client
     * @param elyBy     the game gets its skins from Ely.by
     */
    GameCommand(GameVersion version, LaunchSettings settings, LaunchAccount account, LaunchEnvironment environment,
                GameAssets assets, List<Path> libraries, Path clientJar, boolean elyBy) {
        this.version = version;
        this.settings = settings;
        this.account = account;
        this.clientJar = clientJar;
        this.elyBy = elyBy;

        String classpath = Stream.concat(libraries.stream(), Stream.of(clientJar))
                .map(Path::toString)
                .collect(Collectors.joining(File.pathSeparator));
        Path gameDirectory = environment.gameDirectory();

        variables.put("auth_player_name", account.username());
        variables.put("auth_uuid", account.uuid());
        variables.put("auth_access_token", account.accessToken());
        variables.put("auth_session", account.legacySession());
        variables.put("auth_xuid", account.xuid());
        variables.put("clientid", "");
        variables.put("user_type", account.userType());
        variables.put("user_properties", "{}");
        variables.put("version_name", version.id());
        variables.put("version_type", version.type());
        variables.put("game_directory", gameDirectory.toString());
        variables.put("assets_root", LauncherPaths.assetsDirectory().toString());
        variables.put("assets_index_name", version.assetsId());
        variables.put("game_assets", assets.directory(gameDirectory).toString());
        variables.put("natives_directory", environment.nativesDirectory().toString());
        variables.put("library_directory", LauncherPaths.librariesDirectory().toString());
        variables.put("classpath", classpath);
        variables.put("classpath_separator", File.pathSeparator);
        variables.put("launcher_name", AppInfo.NAME);
        variables.put("launcher_version", AppInfo.VERSION);
        variables.put("resolution_width", Integer.toString(settings.screenWidth()));
        variables.put("resolution_height", Integer.toString(settings.screenHeight()));
    }

    List<String> build(Path java) {
        command.add(java.toString());
        addJvmArguments();
        command.add(version.mainClass());
        addGameArguments();
        return command;
    }

    private void addJvmArguments() {
        if (OperatingSystem.isMacos()) {
            command.add("-Xdock:name=Minecraft " + version.minecraftId());
        }
        command.add("-Xmx" + settings.memoryMb() + "M");
        command.add("-Xms512M");
        for (String argument : ArgumentText.split(settings.jvmArguments())) {
            // Memory has a setting of its own.
            if (!argument.startsWith("-Xmx") && !argument.startsWith("-Xms")) {
                command.add(fill(argument));
            }
        }

        if (version.jvmArguments().isEmpty()) {
            command.add(LIBRARY_PATH + variables.get("natives_directory"));
            command.add("-Dminecraft.launcher.brand=" + AppInfo.NAME);
            command.add("-Dminecraft.launcher.version=" + AppInfo.VERSION);
        }
        addListed(version.jvmArguments());
        addMissingJvmArguments();
        if (usesBootstrapLauncher()) {
            ignoreClientJar();
        }
        if (needsOfflineMultiplayer()) {
            for (String host : SERVICE_HOSTS) {
                addProperty("-D" + host + "=", "https://nope.invalid");
            }
        }
    }

    /** Version files of mod loaders may forget these, and before 1.13 there were no JVM arguments at all. */
    private void addMissingJvmArguments() {
        addProperty(LIBRARY_PATH, variables.get("natives_directory"));
        if (!command.contains("-cp") && !command.contains("-classpath")) {
            command.add("-cp");
            command.add(variables.get("classpath"));
        }
    }

    private void addProperty(String property, String value) {
        if (indexOf(property) < 0) {
            command.add(property + value);
        }
    }

    private int indexOf(String prefix) {
        for (int i = 0; i < command.size(); i++) {
            if (command.get(i).startsWith(prefix)) {
                return i;
            }
        }
        return -1;
    }

    private boolean usesBootstrapLauncher() {
        return version.mainClass().equals("cpw.mods.bootstraplauncher.BootstrapLauncher")
                || version.hasLibrary("cpw.mods", "bootstraplauncher");
    }

    /**
     * Forge since 1.17 turns every jar of the classpath into a module, except the ones on this list.
     * The client must be there, and its name depends on where the version was installed.
     */
    private void ignoreClientJar() {
        String name = clientJar.getFileName().toString();
        int index = indexOf(IGNORE_LIST);
        if (index < 0) {
            command.add(IGNORE_LIST + name);
            return;
        }

        String list = command.get(index).substring(IGNORE_LIST.length());
        boolean ignored = Stream.of(list.split(","))
                .map(String::trim)
                .anyMatch(prefix -> !prefix.isEmpty() && name.startsWith(prefix));
        if (!ignored) {
            command.set(index, IGNORE_LIST + (list.isBlank() ? name : list + "," + name));
        }
    }

    /**
     * 1.16.4 and 1.16.5 turn multiplayer off for players without a Microsoft account. They do not when
     * the services cannot be reached.
     */
    private boolean needsOfflineMultiplayer() {
        return !elyBy && !account.isOnline()
                && Stream.of(version.launchId(), version.id(), version.jarId(), version.clientId())
                .anyMatch(id -> id.contains("1.16.4") || id.contains("1.16.5"));
    }

    private void addGameArguments() {
        for (String argument : ArgumentText.split(version.legacyArguments())) {
            command.add(fill(argument));
        }
        addListed(version.gameArguments());

        if (settings.fullscreen()) {
            if (!command.contains("--fullscreen")) {
                command.add("--fullscreen");
            }
        } else if (!command.contains("--width")) {
            command.add("--width");
            command.add(variables.get("resolution_width"));
            command.add("--height");
            command.add(variables.get("resolution_height"));
        }
    }

    /** An argument is a text, or a text (or several) with rules for when it is needed. */
    private void addListed(JsonArray arguments) {
        Set<String> features = settings.fullscreen() ? Set.of() : Set.of("has_custom_resolution");
        for (Object item : arguments) {
            if (item instanceof String text) {
                command.add(fill(text));
            } else if (item instanceof JsonObject json && Rules.allow(json.getArray("rules"), features)) {
                addValue(json.get("value"));
            }
        }
    }

    private void addValue(Object value) {
        if (value instanceof String text) {
            command.add(fill(text));
        } else if (value instanceof JsonArray values) {
            values.forEach(this::addValue);
        }
    }

    /** Puts values in place of ${variables}. */
    private String fill(String argument) {
        if (!argument.contains("${")) {
            return argument;
        }
        for (Map.Entry<String, String> variable : variables.entrySet()) {
            argument = argument.replace("${" + variable.getKey() + "}", variable.getValue());
        }
        return argument;
    }
}
