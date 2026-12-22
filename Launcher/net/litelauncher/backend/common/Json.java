package net.litelauncher.backend.common;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;
import com.grack.nanojson.JsonWriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Everything the launcher does with JSON goes through here. */
public final class Json {

    private Json() {
    }

    public static JsonObject parse(String text) throws IOException {
        try {
            return JsonParser.object().from(text);
        } catch (JsonParserException exception) {
            throw new IOException("Invalid JSON.", exception);
        }
    }

    public static JsonArray parseArray(String text) throws IOException {
        try {
            return JsonParser.array().from(text);
        } catch (JsonParserException exception) {
            throw new IOException("Invalid JSON.", exception);
        }
    }

    public static JsonObject read(Path file) throws IOException {
        return parse(Files.readString(file));
    }

    /** Writes readable JSON and replaces the file in one step, so a crash never leaves half of it. */
    public static void write(Path file, JsonObject json) throws IOException {
        FileUtils.writeAtomic(file, JsonWriter.indent("  ").string().value(json).done());
    }

    public static String compact(Object value) {
        return JsonWriter.string().value(value).done();
    }

    /** The object elements of an array; anything else in it, or a missing array, is skipped. */
    public static List<JsonObject> objects(JsonArray array) {
        List<JsonObject> result = new ArrayList<>();
        if (array == null) {
            return result;
        }
        for (Object item : array) {
            if (item instanceof JsonObject object) {
                result.add(object);
            }
        }
        return result;
    }

    /** Walks into nested objects; returns an empty object when any of them is missing. */
    public static JsonObject object(JsonObject root, String... path) {
        JsonObject current = root;
        for (String key : path) {
            current = current.getObject(key);
            if (current == null) {
                return new JsonObject();
            }
        }
        return current;
    }
}
