package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.platform.OperatingSystem;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Conditions in version files: which system a library is for, which option an argument needs. */
final class Rules {

    private Rules() {
    }

    static boolean allow(JsonArray rules) {
        return allow(rules, Set.of());
    }

    /** Nothing is allowed until a rule says so, and the last rule that matches wins. */
    static boolean allow(JsonArray rules, Set<String> features) {
        if (rules == null || rules.isEmpty()) {
            return true;
        }
        boolean allowed = false;
        for (JsonObject rule : Json.objects(rules)) {
            if (matches(rule, features)) {
                allowed = "allow".equalsIgnoreCase(rule.getString("action", "allow"));
            }
        }
        return allowed;
    }

    private static boolean matches(JsonObject rule, Set<String> features) {
        for (Map.Entry<String, Object> feature : Json.object(rule, "features").entrySet()) {
            boolean expected = Boolean.TRUE.equals(feature.getValue());
            if (expected != features.contains(feature.getKey())) {
                return false;
            }
        }
        return matchesSystem(Json.object(rule, "os"));
    }

    private static boolean matchesSystem(JsonObject os) {
        String name = os.getString("name");
        if (name != null && !name.equals(OperatingSystem.current().minecraftRuleName())) {
            return false;
        }
        String arch = os.getString("arch");
        if (arch != null && !System.getProperty("os.arch", "").toLowerCase(Locale.ROOT).matches(arch)) {
            return false;
        }
        String version = os.getString("version");
        return version == null || System.getProperty("os.version", "").matches(version);
    }
}
