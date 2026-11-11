package com.enderio.enderio.screenshottests.check;

import java.util.HashMap;
import java.util.Map;

/**
 * Detects screenshots that show (almost) one flat colour, e.g. a black frame because nothing was rendered yet.
 *
 * @param maxDominantRatio largest share of the most common colour for the image to count as rendered
 */
public record BlankImageDetector(double maxDominantRatio) {

    public static final BlankImageDetector DEFAULT = new BlankImageDetector(0.98);

    public record Result(int dominantColor, double dominantRatio, boolean blank) {
        public String describe() {
            return String.format(java.util.Locale.ROOT, "%.1f%% of the pixels are #%06X", dominantRatio * 100, dominantColor & 0xFFFFFF);
        }
    }

    public Result analyze(ArgbImage image) {
        Map<Integer, Integer> counts = new HashMap<>();
        int dominant = 0;
        int dominantCount = 0;
        for (int argb : image.pixels()) {
            // Ignore the lowest bits so dithering / noise does not split one flat colour.
            int key = argb & 0xF8F8F8;
            int count = counts.merge(key, 1, Integer::sum);
            if (count > dominantCount) {
                dominantCount = count;
                dominant = key;
            }
        }

        double ratio = (double) dominantCount / image.pixels().length;
        return new Result(dominant, ratio, ratio > maxDominantRatio);
    }
}
