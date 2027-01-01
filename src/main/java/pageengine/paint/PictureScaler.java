package pageengine.paint;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Changes the size of a picture. Every new pixel is the average of the old ones around its place; the closer they are, the
 * more they count.
 */
final class PictureScaler {

    private static final int CHANNELS = 4;

    /**
     * The old pixels that one new pixel is made from, along one direction.
     *
     * @param shares how much each of them counts, one in total
     */
    private record Mix(int first, float[] shares) {
    }

    private final BufferedImage source;
    private final Mix[] columns;
    private final Mix[] rows;
    /** Rows of the old picture that already have their new width. */
    private final Map<Integer, float[]> finishedRows = new HashMap<>();

    private PictureScaler(BufferedImage source, int width, int height, Rectangle part) {
        this.source = source;
        columns = mixes(source.getWidth(), width, part.x, part.width);
        rows = mixes(source.getHeight(), height, part.y, part.height);
    }

    /** @param part what is needed of the picture in its new size */
    static BufferedImage scale(BufferedImage source, int width, int height, Rectangle part) {
        if (width == source.getWidth() && height == source.getHeight()) {
            return source.getSubimage(part.x, part.y, part.width, part.height);
        }
        return new PictureScaler(source, width, height, part).scale();
    }

    private static Mix[] mixes(int oldSize, int newSize, int start, int count) {
        double step = (double) oldSize / newSize;
        double reach = Math.max(1, step);
        Mix[] mixes = new Mix[count];
        for (int i = 0; i < count; i++) {
            double center = (start + i + 0.5) * step - 0.5;
            int first = Math.max(0, (int) Math.floor(center - reach) + 1);
            int last = Math.min(oldSize - 1, (int) Math.ceil(center + reach) - 1);
            float[] shares = new float[last - first + 1];
            double sum = 0;
            for (int j = 0; j < shares.length; j++) {
                sum += 1 - Math.abs(first + j - center) / reach;
            }
            for (int j = 0; j < shares.length; j++) {
                shares[j] = (float) ((1 - Math.abs(first + j - center) / reach) / sum);
            }
            mixes[i] = new Mix(first, shares);
        }
        return mixes;
    }

    private BufferedImage scale() {
        BufferedImage result = new BufferedImage(columns.length, rows.length, BufferedImage.TYPE_INT_ARGB);
        float[] mixed = new float[columns.length * CHANNELS];
        int[] pixels = new int[columns.length];
        for (int y = 0; y < rows.length; y++) {
            Mix mix = rows[y];
            finishedRows.keySet().removeIf(row -> row < mix.first);
            Arrays.fill(mixed, 0);
            for (int i = 0; i < mix.shares.length; i++) {
                float[] row = finishedRows.computeIfAbsent(mix.first + i, this::scaleRow);
                for (int x = 0; x < mixed.length; x++) {
                    mixed[x] += row[x] * mix.shares[i];
                }
            }
            for (int x = 0; x < pixels.length; x++) {
                pixels[x] = toPixel(mixed, x * CHANNELS);
            }
            result.setRGB(0, y, pixels.length, 1, pixels, 0, pixels.length);
        }
        return result;
    }

    /** Colors are multiplied with their alpha, so that the color of transparent pixels does not count. */
    private float[] scaleRow(int y) {
        int[] old = source.getRGB(0, y, source.getWidth(), 1, null, 0, source.getWidth());
        float[] row = new float[columns.length * CHANNELS];
        for (int x = 0; x < columns.length; x++) {
            Mix mix = columns[x];
            for (int i = 0; i < mix.shares.length; i++) {
                int pixel = old[mix.first + i];
                float alpha = (pixel >>> 24) * mix.shares[i];
                row[x * CHANNELS] += alpha;
                row[x * CHANNELS + 1] += (pixel >> 16 & 0xff) * alpha;
                row[x * CHANNELS + 2] += (pixel >> 8 & 0xff) * alpha;
                row[x * CHANNELS + 3] += (pixel & 0xff) * alpha;
            }
        }
        return row;
    }

    private static int toPixel(float[] mixed, int start) {
        float alpha = mixed[start];
        if (alpha < 0.5f) {
            return 0;
        }
        int pixel = Math.min(255, Math.round(alpha));
        for (int i = 1; i < CHANNELS; i++) {
            pixel = pixel << 8 | Math.min(255, Math.round(mixed[start + i] / alpha));
        }
        return pixel;
    }
}
