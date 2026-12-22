package net.litelauncher.frontend.skin;

/**
 * One side of a box with its texture.
 *
 * @param texture premultiplied ARGB, already shaded
 * @param corner  where the first pixel of the texture is
 * @param right   from the corner along the first line of the texture
 * @param down    from the corner along its first column
 * @param outer   belongs to the second layer of the skin and lies over the first one
 */
record Face(int[] texture, int width, int height, Vector normal, Vector corner, Vector right, Vector down,
            boolean outer) {
}
