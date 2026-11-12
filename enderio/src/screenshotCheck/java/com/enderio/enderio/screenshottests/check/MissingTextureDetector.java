package com.enderio.enderio.screenshottests.check;

/**
 * Finds Minecraft's missing texture (magenta {@code #F800F8} / black checkerboard) in a screenshot.
 * <p>
 * In the world the texture is shaded (side faces are darker), mip-mapped (magenta and black blend into dark magenta)
 * and lit, so this looks for <em>magenta-ish</em> pixels: red and blue roughly equal and green close to zero. Ender IO
 * has purple textures, but those have much more blue than red, so they do not match; the big item filters are drawn
 * in Ender IO's own magenta {@code #FF26FF}, whose green (38, about 1/7 of red/blue) is far above the missing
 * texture's 0, so green must stay below 1/8 of red and blue.
 *
 * @param minMagentaPixels how many magenta pixels count as a missing texture. A block a few metres away covers
 *                         thousands of pixels, a missing GUI sprite hundreds; a handful of stray pixels is noise.
 */
public record MissingTextureDetector(int minMagentaPixels) {

    public static final MissingTextureDetector DEFAULT = new MissingTextureDetector(32);

    private static final int CELL = 16;

    public record Result(int magentaPixels, int checkerCells, int minX, int minY, int maxX, int maxY, boolean detected) {
        public String describe() {
            if (magentaPixels == 0) {
                return "no missing-texture pixels";
            }

            return magentaPixels + " missing-texture (magenta) pixels in [" + minX + "," + minY + " .. " + maxX + "," + maxY + "], "
                + checkerCells + " " + CELL + "px cells with the magenta/black checker pattern";
        }
    }

    public static boolean isMagenta(int argb) {
        int r = ArgbImage.red(argb);
        int g = ArgbImage.green(argb);
        int b = ArgbImage.blue(argb);
        int max = Math.max(r, b);
        int min = Math.min(r, b);
        return max >= 48
            && Math.abs(r - b) * 5 <= max  // red ~ blue (within 20%)
            && g * 8 <= min;               // green near zero (the missing texture has none)
    }

    public static boolean isNearBlack(int argb) {
        return ArgbImage.red(argb) < 24 && ArgbImage.green(argb) < 24 && ArgbImage.blue(argb) < 24;
    }

    public Result analyze(ArgbImage image) {
        int magenta = 0;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;

        int cellsX = (image.width() + CELL - 1) / CELL;
        int cellsY = (image.height() + CELL - 1) / CELL;
        int[] cellMagenta = new int[cellsX * cellsY];
        int[] cellBlack = new int[cellsX * cellsY];

        for (int y = 0; y < image.height(); y++) {
            for (int x = 0; x < image.width(); x++) {
                int argb = image.get(x, y);
                int cell = (y / CELL) * cellsX + (x / CELL);
                if (isMagenta(argb)) {
                    magenta++;
                    cellMagenta[cell]++;
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                } else if (isNearBlack(argb)) {
                    cellBlack[cell]++;
                }
            }
        }

        int checkerCells = 0;
        for (int i = 0; i < cellMagenta.length; i++) {
            if (cellMagenta[i] >= 8 && cellBlack[i] >= 8) {
                checkerCells++;
            }
        }

        if (magenta == 0) {
            return new Result(0, 0, 0, 0, 0, 0, false);
        }

        return new Result(magenta, checkerCells, minX, minY, maxX, maxY, magenta >= minMagentaPixels);
    }
}
