package net.litelauncher.backend.java;

import java.util.Locale;

/** A Java archive offered by the manifest. */
record JavaPackage(String name, String url, String sha1, long size) {

    boolean isZip() {
        return name.toLowerCase(Locale.ROOT).endsWith(".zip");
    }

    boolean isTarGz() {
        return name.toLowerCase(Locale.ROOT).endsWith(".tar.gz");
    }

    String archiveExtension() {
        return isZip() ? ".zip" : ".tar.gz";
    }
}
