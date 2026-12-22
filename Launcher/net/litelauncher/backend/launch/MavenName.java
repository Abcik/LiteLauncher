package net.litelauncher.backend.launch;

/** The name of a library, group:artifact:version[:classifier][@extension]. */
record MavenName(String group, String artifact, String version, String classifier, String extension) {

    /** Returns null for a name that is not built this way. */
    static MavenName parse(String name) {
        String extension = "jar";
        int extensionMark = name.indexOf('@');
        if (extensionMark >= 0) {
            extension = name.substring(extensionMark + 1);
            name = name.substring(0, extensionMark);
        }

        String[] parts = name.split(":");
        if (parts.length < 3 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) {
            return null;
        }
        return new MavenName(parts[0], parts[1], parts[2], parts.length > 3 ? parts[3] : "", extension);
    }

    MavenName withClassifier(String value) {
        return new MavenName(group, artifact, version, value, extension);
    }

    boolean is(String group, String artifact) {
        return this.group.equals(group) && this.artifact.equals(artifact);
    }

    /** The name without the version: a newer library replaces the one with the same key. */
    String moduleKey() {
        String key = group + ":" + artifact;
        return classifier.isEmpty() ? key : key + ":" + classifier;
    }

    /** Where Maven repositories and the libraries folder keep it. */
    String path() {
        String suffix = classifier.isEmpty() ? "" : "-" + classifier;
        return group.replace('.', '/') + "/" + artifact + "/" + version
                + "/" + artifact + "-" + version + suffix + "." + extension;
    }
}
