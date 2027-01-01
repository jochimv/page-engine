package pageengine.compare;

import java.awt.image.BufferedImage;

/**
 * The difference between two pictures of the same size.
 *
 * @param image a pale copy of the first picture, with red where the second one is different
 * @param share the share of pixels that are not exactly the same, from 0 to 1
 */
record PictureDifference(BufferedImage image, double share) {

    static PictureDifference between(BufferedImage first, BufferedImage second) {
        int width = first.getWidth();
        int height = first.getHeight();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        long different = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int rgb = first.getRGB(x, y);
                int distance = distance(rgb, second.getRGB(x, y));
                if (distance > 0) {
                    different++;
                }
                int pale = 255 - (255 - brightness(rgb)) / 5;
                int notRed = Math.max(0, pale - 2 * distance);
                image.setRGB(x, y, pale << 16 | notRed << 8 | notRed);
            }
        }
        return new PictureDifference(image, (double) different / (width * (long) height));
    }

    /** The largest difference of the red, green and blue parts. */
    private static int distance(int rgb1, int rgb2) {
        int distance = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            distance = Math.max(distance, Math.abs((rgb1 >> shift & 255) - (rgb2 >> shift & 255)));
        }
        return distance;
    }

    private static int brightness(int rgb) {
        return ((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255)) / 3;
    }
}
