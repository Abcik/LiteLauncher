package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.platform.LauncherPaths;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The Minecraft window on Linux: which display server it uses and which dock icon it gets.
 *
 * Docks (GNOME, KDE, ...) take a window's icon from the .desktop file whose StartupWMClass equals
 * the window's WM_CLASS class (on Wayland: whose name equals the app_id). Minecraft ships no such
 * file, so the launcher writes a hidden one for the class of each launch, with the Minecraft icon
 * taken from the game's own assets.
 *
 * The class depends on the window library of the version:
 * - SDL3 (26.3-snapshot-4 and newer): SDL_APP_ID sets both the class and the Wayland app_id.
 *   SDL3 supports Wayland natively and picks it itself, as Mojang intends. On GNOME this costs
 *   the title bar: GNOME draws none for Wayland clients, and libdecor's GTK plugin refuses to work
 *   outside the process's main thread (Java runs main() on another one); the cairo plugin, if
 *   installed, may draw one. Forcing XWayland (SDL_VIDEO_DRIVER=x11) breaks OpenGL: SDL then wants
 *   a GLX library, but LWJGL still sees a Wayland session and hands it EGL.
 * - GLFW (1.13 - 26.3-snapshot-3): the class is the window title the game opens with, e.g.
 *   "Minecraft 1.21.11", and nothing outside the game can change it. GLFW Wayland windows get
 *   no title bar and no icon on GNOME, so these versions run through XWayland.
 * - LWJGL 2 (up to 1.12.2): -DLWJGL_WM_CLASS sets the class (LWJGL 2.9.1+; 2.9.0, used up to
 *   1.7.2, sets no class at all). X11 only.
 */
final class LinuxGameWindow {

    private enum Toolkit {
        LWJGL2,
        GLFW,
        SDL3
    }

    private static final String APP_ID = "litelauncher-minecraft";
    private static final String VANILLA_MAIN = "net.minecraft.client.main.Main";
    /** Since 1.15.2-pre1 the title gets a "*" when the game is modded (brand or unsigned jar). */
    private static final int MODDED_MARK_WORLD_VERSION = 2228;
    /** Largest first: new versions have icons up to 256x256, old ones only 32x32. */
    private static final List<String> ICONS = List.of(
            "icons/icon_256x256.png",
            "icons/icon_128x128.png",
            "icons/icon_48x48.png",
            "icons/icon_32x32.png"
    );

    private final Toolkit toolkit;
    private final String windowClass;

    /** @param clientJar the original client, not a patched one */
    LinuxGameWindow(GameVersion version, ClientJar clientJar) {
        toolkit = toolkit(version);
        windowClass = toolkit == Toolkit.GLFW ? glfwTitle(version, clientJar) : APP_ID;
        LauncherLog.info("Linux game window: " + toolkit + ", class " + windowClass);
    }

    private static Toolkit toolkit(GameVersion version) {
        if (version.hasLibrary("org.lwjgl", "lwjgl-sdl")) {
            return Toolkit.SDL3;
        }
        return version.hasLibrary("org.lwjgl", "lwjgl-glfw") ? Toolkit.GLFW : Toolkit.LWJGL2;
    }

    /** The title GLFW versions open their window with: "Minecraft[*] <version name>". */
    private static String glfwTitle(GameVersion version, ClientJar clientJar) {
        try (ZipFile jar = new ZipFile(clientJar.file().toFile())) {
            ZipEntry entry = jar.getEntry("version.json");
            if (entry != null) {
                byte[] text = jar.getInputStream(entry).readAllBytes();
                JsonObject info = Json.parse(new String(text, StandardCharsets.UTF_8));
                boolean marked = info.getInt("world_version", 0) >= MODDED_MARK_WORLD_VERSION
                        && (!version.mainClass().equals(VANILLA_MAIN) || !isSigned(jar));
                return (marked ? "Minecraft* " : "Minecraft ") + info.getString("name", clientJar.versionId());
            }
        } catch (IOException exception) {
            LauncherLog.error("Unable to find out the window title.", exception);
        }
        // 1.13 has no version.json, its title is always like this.
        return "Minecraft " + clientJar.versionId();
    }

    private static boolean isSigned(ZipFile jar) {
        return jar.stream()
                .map(ZipEntry::getName)
                .anyMatch(name -> name.startsWith("META-INF/") && name.endsWith(".SF"));
    }

    /** Sets the display server and the window class of the game. */
    void applyTo(ProcessBuilder game) {
        Map<String, String> environment = game.environment();
        boolean wayland = environment.containsKey("WAYLAND_DISPLAY");
        switch (toolkit) {
            case SDL3 -> {
                environment.put("SDL_APP_ID", APP_ID);
                // NVIDIA's threaded optimizations break EGL on Wayland: once a context exists, the
                // next GL window fails with EGL_BAD_DISPLAY and the OpenGL backend gives up. The
                // driver reads this at startup only, so the game's own setenv comes too late.
                if (wayland) {
                    environment.putIfAbsent("__GL_THREADED_OPTIMIZATIONS", "0");
                    LauncherLog.info("Wayland: NVIDIA threaded optimizations are off.");
                }
            }
            case GLFW -> {
                if (wayland && Strings.hasText(environment.get("DISPLAY"))) {
                    environment.remove("WAYLAND_DISPLAY");
                    LauncherLog.info("GLFW will use XWayland.");
                }
            }
            case LWJGL2 -> game.command().add(1, "-DLWJGL_WM_CLASS=" + APP_ID);
        }
    }

    /** Gives the window its icon. The game can live without it, so this never fails a launch. */
    void writeDesktopEntry(GameAssets assets) {
        try {
            Path icon = LauncherPaths.dataDirectory().resolve("linux").resolve("minecraft-icon.png");
            updateIcon(assets, icon);
            if (!Files.isRegularFile(icon)) {
                return;
            }
            Path entry = applicationsDirectory().resolve(entryName() + ".desktop");
            String text = desktopEntry(icon);
            if (!Files.isRegularFile(entry) || !Files.readString(entry).equals(text)) {
                FileUtils.writeAtomic(entry, text);
            }
        } catch (IOException exception) {
            LauncherLog.error("Unable to prepare the Minecraft dock icon.", exception);
        }
    }

    /** On Wayland the entry is found by its name, so for the app_id it must be the same. */
    private String entryName() {
        if (windowClass.equals(APP_ID)) {
            return APP_ID;
        }
        String slug = windowClass.toLowerCase(Locale.ROOT)
                .replace("*", " modded")
                .replaceAll("[^a-z0-9.]+", "-");
        return "litelauncher-" + slug;
    }

    /** Takes the best icon of this version, unless a larger one is already in place. */
    private static void updateIcon(GameAssets assets, Path target) throws IOException {
        for (String name : ICONS) {
            Path icon = assets.find(name);
            if (icon != null) {
                if (width(icon) > width(target)) {
                    FileUtils.copyAtomic(icon, target);
                }
                return;
            }
        }
    }

    private static int width(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return 0;
        }
        BufferedImage image = ImageIO.read(file.toFile());
        return image == null ? 0 : image.getWidth();
    }

    private String desktopEntry(Path icon) {
        Path launcher = LauncherPaths.launcherDirectory().resolve("bootstrap").resolve("launch-litelauncher.sh");
        // Exec is required by the format; opening the icon from the dock starts the launcher.
        // NoDisplay: this is not an application of its own, it only lends its icon to game windows.
        return """
                [Desktop Entry]
                Version=1.0
                Type=Application
                Name=Minecraft
                Comment=Minecraft started from LiteLauncher
                Exec="%s"
                Icon=%s
                Terminal=false
                Categories=Game;
                NoDisplay=true
                StartupWMClass=%s
                """.formatted(escapeExec(launcher), icon.toAbsolutePath(), windowClass);
    }

    private static String escapeExec(Path path) {
        return path.toAbsolutePath().toString().replaceAll("[\\\\\"$`]", "\\\\$0");
    }

    private static Path applicationsDirectory() {
        String dataHome = System.getenv("XDG_DATA_HOME");
        Path base = Strings.hasText(dataHome)
                ? Path.of(dataHome)
                : Path.of(System.getProperty("user.home"), ".local", "share");
        return base.resolve("applications");
    }
}
