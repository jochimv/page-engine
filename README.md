# Page Engine

A small browser engine in Java. It reads an HTML page with CSS, works out where everything goes, and draws it into a picture.
A comparison report shows that picture next to the one from Chrome.

It uses only what comes with Java: no HTML, CSS or browser library.

## Use it

You need Java 21 or newer. Maven is not needed, the wrapper downloads it.

    ./mvnw verify
    java -jar target/page-engine.jar render pages/20-article.html article.png --width=800
    java -jar target/page-engine.jar boxes pages/20-article.html
    java -jar target/page-engine.jar compare pages report

- `render` draws a page into a PNG that is as high as the page, up to 16384 pixels.
- `boxes` prints every box with its position and size.
- `compare` draws every page in a folder with this engine and with the installed Chrome, and writes `report/index.html`. It
  shows both pictures, a picture of the differences, the share of different pixels, and every block that is more than one
  pixel away from where Chrome puts it. If Chrome is not found, set the environment variable `CHROME` to its program file.

All commands take `--width`, the width of the window in pixels. It is 800 if you leave it out.

## What it can do

- **HTML:** elements, attributes, text, comments, character references, and pages with missing or wrong end tags. Files are
  read as UTF-8.
- **CSS:** `<style>` elements, `style` attributes, style sheets in files with `<link>` and `@import`, and `@media` by the
  width of the window. Selectors by element, class, id, attribute, descendant, child and sibling, and `:first-child`,
  `:last-child`, `:nth-child()`, `:not()`, `:link` and `:root`. Specificity, `!important`, inheritance, `inherit`, `initial` and
  `unset`. What it does not know is skipped.
- **Boxes:** `display` (`block`, `inline`, `inline-block`, `list-item`, `none`), `width`, `height`, their `min-` and `max-` forms, `box-sizing`, `margin`,
  `padding`, `border`, `border-radius`, `box-shadow`, `opacity`, `overflow: hidden`,
  `position: relative`.
- **Backgrounds:** a color and one image, with `background-position`, `background-repeat` and `background-size`.
- **Text:** `color`, `font-size`, `font-weight`, `font-style`, `line-height`, `text-align`, `text-indent`, `text-transform`,
  `text-decoration` (line, style and color), `letter-spacing`, `white-space`, `overflow-wrap`, `word-break`.
- **Lines and lists:** `vertical-align`, `list-style-type` (signs, numbers, letters and Roman numbers), `list-style-position`.
- **Images:** PNG, JPEG and GIF files with their own size, or one from `width` and `height` as properties or attributes. A
  missing image shows its `alt` text, and a moving one its first frame.
- **Units:** px, pt, em, rem, vw, vh, % and `calc()`.
- **More:** text from `::before` and `::after`, custom properties with `var()`.
- **Layout:** blocks with collapsing margins, and lines of text and inline elements.

Good to know:

- All text is drawn in Liberation Sans, which is part of this repository. Letters are filled outlines, so a page gives the same
  picture on every computer. Chrome adjusts letters to the pixels, so their edges look slightly different there.
- A page can only use files from its own folder and the folders inside of it. Nothing is loaded from the internet.
- Pages are always laid out in standards mode, with or without a doctype.
- Percentage heights of the root element, and vh, refer to a window that is 600 pixels high.
- Border styles other than `solid`, `dashed`, `dotted` and `double` are drawn as solid lines.

## How it works

| Package   | Task                                                                  |
|-----------|-----------------------------------------------------------------------|
| `html`    | reads the source into a tree of elements                              |
| `css`     | reads style sheets into rules, and matches selectors                  |
| `style`   | finds the value of every property for an element                      |
| `image`   | reads image files                                                     |
| `font`    | measures text and gives the outlines of letters                       |
| `layout`  | turns elements into boxes and gives them a position and size          |
| `paint`   | draws the boxes                                                       |
| `compare` | asks Chrome for its picture and positions, and writes the report      |

## What it does not do

- Floats, `position: absolute`, `fixed` and `sticky`, stacking with `z-index`
- Flexbox, grid, tables
- The complete HTML rules for broken pages, and the official html5lib and web-platform tests
- Saved real websites as a test
- Languages written from right to left, hyphenation, web fonts
- JavaScript, forms, a browser window, loading pages from the internet
- Making large pages fast, or updating only what changed

## License

The code is under the [MIT License](LICENSE). The font is under the
[SIL Open Font License](src/main/resources/pageengine/font/LICENSE.txt).
