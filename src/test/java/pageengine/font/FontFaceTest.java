package pageengine.font;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FontFaceTest {

    private final FontFace regular = FontFace.of(false, false);

    @Test
    void measuresInUnitsOfTheFont() {
        assertArrayEquals(new double[] {0, 1139, 1708}, regular.positions("a ", true));
        assertArrayEquals(new double[] {0}, regular.positions("", true));
    }

    @Test
    void movesSomePairsOfLettersCloserTogether() {
        double[] together = regular.positions("AV", true);
        assertTrue(together[2] < 1366 + 1366, "width " + together[2]);
    }

    @Test
    void measuresLongTextsCompletely() {
        double[] positions = regular.positions("a".repeat(10_000), true);
        assertEquals(1139.0 * 10_000, positions[10_000]);
        assertEquals(1139.0 * 5_000, positions[5_000]);
    }

    @Test
    void positionsNeverGoBackInOrdinaryText() {
        String text = "Office affluent file, T.V. AVATAR \u00e9\u0301 \ud83d\ude00 \u0001 end";
        double[] positions = regular.positions(text, true);
        for (int i = 1; i < positions.length; i++) {
            assertTrue(positions[i] >= positions[i - 1], "at " + i);
        }
    }

    @Test
    void hasFourDifferentFaces() {
        assertEquals(1251, FontFace.of(true, false).positions("b", true)[1]);
        assertTrue(FontFace.of(false, true).outline("l", true, 0).getBounds2D().getWidth()
                > regular.outline("l", true, 0).getBounds2D().getWidth());
        assertTrue(FontFace.of(true, true).outline("l", true, 0).getBounds2D().getWidth()
                > FontFace.of(false, true).outline("l", true, 0).getBounds2D().getWidth());
    }

    @Test
    void roundsHeightsToPixels() {
        assertEquals(14, regular.ascent(16));
        assertEquals(3, regular.descent(16));
        assertEquals(18, regular.lineHeight(16));
    }
}
