package pageengine.compare;

import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;
import pageengine.font.FontFace;

/** Makes Chrome use the same font as the engine. */
final class FontStyle {

    private FontStyle() {
    }

    /**
     * Puts a doctype and a style sheet in front of the page. What belongs to the head of the page still ends up in its head
     * then, and a second doctype is ignored.
     */
    static String addTo(String pageSource) throws IOException {
        StringBuilder css = new StringBuilder();
        for (boolean bold : new boolean[] {false, true}) {
            for (boolean italic : new boolean[] {false, true}) {
                try (InputStream file = FontFace.openFile(bold, italic)) {
                    css.append("@font-face { font-family: PageEngine; font-weight: %s; font-style: %s; src: url(data:font/ttf;base64,%s) }"
                            .formatted(bold ? "bold" : "normal", italic ? "italic" : "normal",
                                    Base64.getEncoder().encodeToString(file.readAllBytes())));
                }
            }
        }
        return "<!DOCTYPE html><meta charset=\"utf-8\"><style>" + css
                + "* { font-family: PageEngine !important }</style>" + pageSource;
    }
}
