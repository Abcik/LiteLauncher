package net.litelauncher.backend.modpack;

import java.text.Normalizer;
import java.util.Locale;

/** Makes a folder name out of a modpack name: "Fabulously Optimized", "6.4.0" -> "fabulously-optimized-6.4.0". */
final class ModpackId {

    private static final int MAX_LENGTH = 120;
    private static final String FALLBACK = "modpack";

    private ModpackId() {
    }

    static String of(String name, String versionId) {
        String id = trim(slug(name) + "-" + slug(versionId));
        if (id.length() > MAX_LENGTH) {
            id = trim(id.substring(0, MAX_LENGTH));
        }
        return id.isEmpty() ? FALLBACK : id;
    }

    /** Letters of any language stay, accents are dropped and everything else becomes a dash. */
    private static String slug(String text) {
        String slug = Normalizer.normalize(text, Normalizer.Form.NFKD)
                .replaceAll("\\p{Mn}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{Nd}._]+", "-");
        return trim(slug);
    }

    private static String trim(String id) {
        return id.replaceAll("^[-._]+|[-._]+$", "");
    }
}
