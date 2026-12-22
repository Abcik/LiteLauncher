package net.litelauncher.backend.common;

public final class Strings {

    private Strings() {
    }

    public static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** Trimmed text, or null when there is nothing but whitespace. */
    public static String textOrNull(String value) {
        return hasText(value) ? value.trim() : null;
    }

    /** The first value with any text in it, or an empty string. */
    public static String first(String... values) {
        for (String value : values) {
            if (hasText(value)) {
                return value;
            }
        }
        return "";
    }

    /** The first value with any text in it, trimmed, or null. */
    public static String firstOrNull(String... values) {
        return textOrNull(first(values));
    }

    /** Makes any text safe to use as a single file name. */
    public static String fileName(String value) {
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
