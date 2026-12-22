package net.litelauncher.app;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.launch.LaunchSettings;
import net.litelauncher.backend.platform.Desktop;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.backend.platform.SystemMemory;
import net.litelauncher.common.AppInfo;
import net.litelauncher.common.Language;
import net.litelauncher.common.Theme;

import javax.swing.Timer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Everything the launcher remembers between runs, except the accounts. */
public final class Settings {

    /** Typing or dragging changes a value many times in a row, the file is written once after that. */
    private static final int SAVE_DELAY_MILLIS = 500;
    private static final int DEFAULT_SCREEN_WIDTH = 854;
    private static final int DEFAULT_SCREEN_HEIGHT = 480;

    private final EventBus events;
    private final Timer saveTimer = new Timer(SAVE_DELAY_MILLIS, _ -> save());

    private int scale = Desktop.preferredScale(AppInfo.WIDTH, AppInfo.HEIGHT);
    private Language language = Language.ENGLISH;
    private Theme theme = Theme.LIGHT;
    private String colorThemeId;

    private boolean autoMemory = true;
    private int memory = SystemMemory.automaticMb();
    private int screenWidth = DEFAULT_SCREEN_WIDTH;
    private int screenHeight = DEFAULT_SCREEN_HEIGHT;
    private boolean fullscreen;
    private String jvmArguments = "";
    private boolean closeAfterLaunch;
    private boolean separateInstances;

    private boolean releasesShown = true;
    private boolean modpacksShown = true;
    private boolean snapshotsShown;
    private boolean legacyShown;

    private String selectedProfileId;
    private String selectedVersionId;

    Settings(EventBus events) {
        this.events = events;
        saveTimer.setRepeats(false);
        load();
    }

    private void load() {
        Path file = LauncherPaths.settingsFile();
        if (!Files.exists(file)) {
            save();
            return;
        }
        try {
            read(Json.read(file));
        } catch (IOException exception) {
            LauncherLog.error("Unable to load settings.", exception);
        }
    }

    private void read(JsonObject json) {
        scale = limitScale(json.getInt("scale", scale));
        language = read(json, "language", language);
        theme = read(json, "theme", theme);
        colorThemeId = json.getString("colorTheme");

        autoMemory = json.getBoolean("autoMemory", autoMemory);
        if (!autoMemory) {
            memory = limitMemory(json.getInt("memoryAmount", memory));
        }
        screenWidth = Math.max(1, json.getInt("screenWidth", screenWidth));
        screenHeight = Math.max(1, json.getInt("screenHeight", screenHeight));
        fullscreen = json.getBoolean("fullscreen", fullscreen);
        jvmArguments = json.getString("jvmArguments", jvmArguments);
        closeAfterLaunch = json.getBoolean("closeAfterLaunch", closeAfterLaunch);
        separateInstances = json.getBoolean("instancesStorageSystem", separateInstances);

        releasesShown = json.getBoolean("releaseFilter", releasesShown);
        modpacksShown = json.getBoolean("modpackFilter", modpacksShown);
        snapshotsShown = json.getBoolean("snapshotFilter", snapshotsShown);
        legacyShown = json.getBoolean("legacyFilter", legacyShown);

        selectedProfileId = json.getString("selectedProfileId");
        selectedVersionId = json.getString("selectedVersionId");
    }

    private static <E extends Enum<E>> E read(JsonObject json, String key, E fallback) {
        try {
            return Enum.valueOf(fallback.getDeclaringClass(), json.getString(key, fallback.name()));
        } catch (IllegalArgumentException _) {
            return fallback;
        }
    }

    public void save() {
        saveTimer.stop();
        JsonObject json = new JsonObject();
        json.put("scale", scale);
        json.put("language", language.name());
        json.put("theme", theme.name());
        json.put("colorTheme", colorThemeId);
        json.put("memoryAmount", memory);
        json.put("autoMemory", autoMemory);
        json.put("screenWidth", screenWidth);
        json.put("screenHeight", screenHeight);
        json.put("fullscreen", fullscreen);
        json.put("jvmArguments", jvmArguments);
        json.put("closeAfterLaunch", closeAfterLaunch);
        json.put("instancesStorageSystem", separateInstances);
        json.put("releaseFilter", releasesShown);
        json.put("modpackFilter", modpacksShown);
        json.put("snapshotFilter", snapshotsShown);
        json.put("legacyFilter", legacyShown);
        json.put("selectedProfileId", selectedProfileId);
        json.put("selectedVersionId", selectedVersionId);
        try {
            Json.write(LauncherPaths.settingsFile(), json);
        } catch (IOException exception) {
            LauncherLog.error("Unable to save settings.", exception);
        }
    }

    private void changed(LauncherEvent event) {
        saveTimer.restart();
        events.emit(event);
    }

    private static int limitScale(int scale) {
        return Math.clamp(scale, 1, Desktop.maximumScale(AppInfo.HEIGHT));
    }

    private static int limitMemory(int megabytes) {
        return Math.clamp(megabytes, SystemMemory.MIN_MB, SystemMemory.maximumMb());
    }

    LaunchSettings forLaunch() {
        return new LaunchSettings(memory, screenWidth, screenHeight, fullscreen, jvmArguments, separateInstances);
    }

    public int scale() {
        return scale;
    }

    public void setScale(int scale) {
        this.scale = limitScale(scale);
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    public Language language() {
        return language;
    }

    public void setLanguage(Language language) {
        this.language = language;
        changed(LauncherEvent.LANGUAGE_CHANGED);
    }

    public Theme theme() {
        return theme;
    }

    public void toggleTheme() {
        theme = theme == Theme.LIGHT ? Theme.DARK : Theme.LIGHT;
        changed(LauncherEvent.THEME_CHANGED);
    }

    /** Null for the standard theme. */
    public String colorThemeId() {
        return colorThemeId;
    }

    public void setColorThemeId(String colorThemeId) {
        this.colorThemeId = colorThemeId;
        changed(LauncherEvent.THEME_CHANGED);
    }

    public boolean autoMemory() {
        return autoMemory;
    }

    public void setAutoMemory(boolean autoMemory) {
        this.autoMemory = autoMemory;
        if (autoMemory) {
            memory = SystemMemory.automaticMb();
        }
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    /** Megabytes. */
    public int memory() {
        return memory;
    }

    public void setMemory(int megabytes) {
        memory = limitMemory(megabytes);
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    public int screenWidth() {
        return screenWidth;
    }

    public void setScreenWidth(int screenWidth) {
        this.screenWidth = Math.max(1, screenWidth);
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    public int screenHeight() {
        return screenHeight;
    }

    public void setScreenHeight(int screenHeight) {
        this.screenHeight = Math.max(1, screenHeight);
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    public boolean fullscreen() {
        return fullscreen;
    }

    public void setFullscreen(boolean fullscreen) {
        this.fullscreen = fullscreen;
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    public String jvmArguments() {
        return jvmArguments;
    }

    public void setJvmArguments(String jvmArguments) {
        this.jvmArguments = jvmArguments;
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    public boolean closeAfterLaunch() {
        return closeAfterLaunch;
    }

    public void setCloseAfterLaunch(boolean closeAfterLaunch) {
        this.closeAfterLaunch = closeAfterLaunch;
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    /** Every version gets a game folder of its own. */
    public boolean separateInstances() {
        return separateInstances;
    }

    void setSeparateInstances(boolean separateInstances) {
        this.separateInstances = separateInstances;
        changed(LauncherEvent.SETTINGS_CHANGED);
    }

    public boolean releasesShown() {
        return releasesShown;
    }

    public void setReleasesShown(boolean shown) {
        releasesShown = shown;
        changed(LauncherEvent.VERSIONS_CHANGED);
    }

    public boolean modpacksShown() {
        return modpacksShown;
    }

    public void setModpacksShown(boolean shown) {
        modpacksShown = shown;
        changed(LauncherEvent.VERSIONS_CHANGED);
    }

    public boolean snapshotsShown() {
        return snapshotsShown;
    }

    public void setSnapshotsShown(boolean shown) {
        snapshotsShown = shown;
        changed(LauncherEvent.VERSIONS_CHANGED);
    }

    public boolean legacyShown() {
        return legacyShown;
    }

    public void setLegacyShown(boolean shown) {
        legacyShown = shown;
        changed(LauncherEvent.VERSIONS_CHANGED);
    }

    String selectedProfileId() {
        return selectedProfileId;
    }

    void setSelectedProfileId(String id) {
        selectedProfileId = id;
        saveTimer.restart();
    }

    String selectedVersionId() {
        return selectedVersionId;
    }

    void setSelectedVersionId(String id) {
        selectedVersionId = id;
        saveTimer.restart();
    }
}
