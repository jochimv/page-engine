package pageengine.paint;

/**
 * Blurs a picture by replacing every pixel three times by the average of its neighbors. That looks like a Gaussian blur, and
 * takes the same time for every radius.
 *
 * @param size how many pixels an average is made of
 */
record Blur(int size) {

    /** Larger ones look the same, but would need more memory. */
    private static final int MAX_SIZE = 500;

    /** @param radius as in style sheets, which is twice the standard deviation */
    static Blur ofRadius(double radius) {
        double size = radius / 2 * 3 * Math.sqrt(2 * Math.PI) / 4 + 0.5;
        return new Blur((int) Math.clamp(size, 1, MAX_SIZE));
    }

    /** How far a pixel can have an effect. */
    int reach() {
        return size == 1 ? 0 : 3 * (size / 2) + 1;
    }

    void apply(float[] pixels, int width, int height) {
        if (size == 1) {
            return;
        }
        for (int y = 0; y < height; y++) {
            blurLine(pixels, y * width, 1, width);
        }
        for (int x = 0; x < width; x++) {
            blurLine(pixels, x, width, height);
        }
    }

    private void blurLine(float[] pixels, int start, int step, int length) {
        int half = size / 2;
        boolean odd = size % 2 == 1;
        // An even number of neighbors has no middle, so the first two averages lean to different sides.
        average(pixels, start, step, length, half, odd ? half : half - 1);
        average(pixels, start, step, length, odd ? half : half - 1, half);
        average(pixels, start, step, length, half, half);
    }

    private static void average(float[] pixels, int start, int step, int length, int before, int after) {
        float[] old = new float[length];
        double sum = 0;
        for (int i = 0; i < length; i++) {
            old[i] = pixels[start + i * step];
            sum += i < after ? old[i] : 0;
        }
        for (int i = 0; i < length; i++) {
            sum += i + after < length ? old[i + after] : 0;
            sum -= i - before - 1 >= 0 ? old[i - before - 1] : 0;
            pixels[start + i * step] = (float) (sum / (before + after + 1));
        }
    }
}
