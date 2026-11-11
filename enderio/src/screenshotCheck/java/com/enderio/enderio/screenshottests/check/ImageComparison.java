package com.enderio.enderio.screenshottests.check;

/**
 * Compares a screenshot against a reference image with a tolerance, because GPU drivers, fonts and timing make exact
 * matches impossible across machines.
 *
 * @param pixelTolerance largest per-channel difference (0-255) for two pixels to still count as equal
 * @param maxDiffRatio   largest fraction of differing pixels for the images to still match
 */
public record ImageComparison(int pixelTolerance, double maxDiffRatio) {

    public static final ImageComparison DEFAULT = new ImageComparison(32, 0.02);

    private static final int DIFF_MARK = 0xFFFF0000;

    public record Result(boolean sizeMismatch, int differingPixels, int totalPixels, int maxChannelDelta, ArgbImage diffImage, boolean matches) {
        public double diffRatio() {
            return totalPixels == 0 ? 1.0 : (double) differingPixels / totalPixels;
        }

        public String describe() {
            if (sizeMismatch) {
                return "size differs from the reference";
            }

            return String.format(java.util.Locale.ROOT, "%d of %d pixels differ (%.3f%%), max channel delta %d",
                differingPixels, totalPixels, diffRatio() * 100, maxChannelDelta);
        }
    }

    public Result compare(ArgbImage expected, ArgbImage actual) {
        if (expected.width() != actual.width() || expected.height() != actual.height()) {
            return new Result(true, actual.width() * actual.height(), actual.width() * actual.height(), 255, actual, false);
        }

        int total = expected.width() * expected.height();
        int differing = 0;
        int maxDelta = 0;
        int[] diff = new int[total];
        int[] e = expected.pixels();
        int[] a = actual.pixels();

        for (int i = 0; i < total; i++) {
            int delta = Math.max(Math.abs(ArgbImage.red(e[i]) - ArgbImage.red(a[i])),
                Math.max(Math.abs(ArgbImage.green(e[i]) - ArgbImage.green(a[i])), Math.abs(ArgbImage.blue(e[i]) - ArgbImage.blue(a[i]))));
            maxDelta = Math.max(maxDelta, delta);
            if (delta > pixelTolerance) {
                differing++;
                diff[i] = DIFF_MARK;
            } else {
                // Faded copy of the actual image, so the red marks have context.
                int grey = (ArgbImage.red(a[i]) + ArgbImage.green(a[i]) + ArgbImage.blue(a[i])) / 3;
                int faded = 160 + grey * 95 / 255;
                diff[i] = ArgbImage.argb(faded, faded, faded);
            }
        }

        boolean matches = (double) differing / total <= maxDiffRatio;
        return new Result(false, differing, total, maxDelta, new ArgbImage(expected.width(), expected.height(), diff), matches);
    }
}
