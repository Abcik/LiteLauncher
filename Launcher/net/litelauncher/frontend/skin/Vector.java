package net.litelauncher.frontend.skin;

/** A point or a direction. The model looks along z, y goes up. */
record Vector(double x, double y, double z) {

    Vector plus(Vector other) {
        return new Vector(x + other.x, y + other.y, z + other.z);
    }

    Vector times(double factor) {
        return new Vector(x * factor, y * factor, z * factor);
    }

    double dot(Vector other) {
        return x * other.x + y * other.y + z * other.z;
    }

    Vector unit() {
        return times(1 / Math.sqrt(dot(this)));
    }

    /** Around the axis from left to right. */
    Vector rotateX(double angle) {
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return new Vector(x, y * cos - z * sin, y * sin + z * cos);
    }

    /** Around the vertical axis. */
    Vector rotateY(double angle) {
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return new Vector(x * cos + z * sin, y, z * cos - x * sin);
    }
}
