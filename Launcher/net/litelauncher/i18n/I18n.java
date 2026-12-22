package net.litelauncher.i18n;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Json;
import net.litelauncher.common.Language;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Interface texts in the current language. */
public final class I18n {

    private static final String RESOURCE = "/i18n/translations.json";
    private static final JsonObject TRANSLATIONS = load();

    private static volatile Language language = Language.ENGLISH;

    private I18n() {
    }

    public static void setLanguage(Language value) {
        language = value;
    }

    public static String text(String key) {
        return text(language, key);
    }

    /** Falls back to English, then to the key itself. */
    public static String text(Language language, String key) {
        String english = Json.object(TRANSLATIONS, Language.ENGLISH.key()).getString(key, key);
        return Json.object(TRANSLATIONS, language.key()).getString(key, english);
    }

    /** Replaces {name} in the text with the value. */
    public static String format(String key, String name, Object value) {
        return format(language, key, name, value);
    }

    public static String format(Language language, String key, String name, Object value) {
        return text(language, key).replace("{" + name + "}", String.valueOf(value));
    }

    private static JsonObject load() {
        try (InputStream stream = I18n.class.getResourceAsStream(RESOURCE)) {
            return Json.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException exception) {
            LauncherLog.error("Unable to load translations.", exception);
            return new JsonObject();
        }
    }
}
