package net.litelauncher.backend.loader;

import java.math.BigInteger;
import java.util.Collection;
import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Stream;

/** Orders build versions the way people read them: 0.16.9 < 0.16.10, "HD_U_I9" < "HD_U_J1". */
final class BuildOrder implements Comparator<String> {

    private static final BuildOrder INSTANCE = new BuildOrder();
    private static final String[] PRERELEASE_MARKS = {"beta", "alpha", "pre", "snapshot", "rc"};

    /** Returns null when there is nothing to choose from. */
    static String latest(Stream<String> versions) {
        return versions.max(INSTANCE).orElse(null);
    }

    static String latestStable(Collection<String> versions) {
        return latest(versions.stream().filter(version -> !isPrerelease(version)));
    }

    static boolean isPrerelease(String version) {
        String lower = version.toLowerCase(Locale.ROOT);
        return Stream.of(PRERELEASE_MARKS).anyMatch(lower::contains);
    }

    @Override
    public int compare(String left, String right) {
        String[] a = split(left);
        String[] b = split(right);
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            int result = compareParts(a[i], b[i]);
            if (result != 0) {
                return result;
            }
        }
        int result = Integer.compare(a.length, b.length);
        return result != 0 ? result : left.compareToIgnoreCase(right);
    }

    /** Cuts the text where digits begin or end: "HD_U_I9" is "HD_U_I" and "9". */
    private static String[] split(String version) {
        return version.split("(?<=\\d)(?=\\D)|(?<=\\D)(?=\\d)");
    }

    private static int compareParts(String left, String right) {
        boolean leftNumber = Character.isDigit(left.charAt(0));
        boolean rightNumber = Character.isDigit(right.charAt(0));
        if (leftNumber && rightNumber) {
            return new BigInteger(left).compareTo(new BigInteger(right));
        }
        if (leftNumber != rightNumber) {
            return leftNumber ? 1 : -1;
        }
        return left.compareToIgnoreCase(right);
    }
}
