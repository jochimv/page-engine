package pageengine.style;

/**
 * The properties for the size of a box. An {@code auto} as a minimum or maximum means that there is none.
 *
 * @param withEdges whether the sizes include padding and border, as {@code box-sizing: border-box} wants it
 */
public record Dimensions(Size width, Size minWidth, Size maxWidth, Size height, Size minHeight, Size maxHeight,
        boolean withEdges) {

    static final Dimensions INITIAL =
            new Dimensions(Size.AUTO, Size.AUTO, Size.AUTO, Size.AUTO, Size.AUTO, Size.AUTO, false);
}
