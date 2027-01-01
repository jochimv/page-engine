package pageengine;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import pageengine.compare.Comparison;
import pageengine.html.HtmlFile;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;
import pageengine.layout.BlockBox;
import pageengine.layout.BlockLayout;
import pageengine.paint.Painter;
import pageengine.paint.PngFile;

/** The command line. */
public final class Main {

    private static final int DEFAULT_WIDTH = 800;
    private static final int MAX_WIDTH = 4096;
    private static final String USAGE = """
            Usage:
              render <page.html> <page.png> [--width=800]   draws the page into a picture
              boxes <page.html> [--width=800]               prints every box with its position and size
              compare <pages> <report> [--width=800]        compares all pages in a folder with Chrome
            """;

    /** A mistake in the command, with a message for the user. */
    private static final class UsageException extends Exception {

        private static final long serialVersionUID = 1;

        UsageException(String message) {
            super(message);
        }
    }

    private Main() {
    }

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");
        PrintStream out = new PrintStream(System.out, false, StandardCharsets.UTF_8);
        int exitCode = run(args, out, System.err);
        out.flush();
        System.exit(exitCode);
    }

    /** Returns 0 if everything went well, 1 if something failed or is misplaced, and 2 if the command was wrong. */
    static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            return run(args, out) ? 0 : 1;
        } catch (UsageException e) {
            err.println(e.getMessage());
            err.print(USAGE);
            return 2;
        } catch (InvalidPathException e) {
            err.println("Not a valid file name: " + e.getInput());
        } catch (NoSuchFileException e) {
            err.println("File or folder not found: " + e.getFile());
        } catch (NotDirectoryException | FileAlreadyExistsException e) {
            err.println("This is a file, not a folder: " + e.getFile());
        } catch (AccessDeniedException e) {
            err.println("No permission for this file or folder: " + e.getFile());
        } catch (IOException e) {
            err.println(e.getMessage());
        } catch (InterruptedException e) {
            err.println("Interrupted");
        }
        return 1;
    }

    private static boolean run(String[] args, PrintStream out) throws UsageException, IOException, InterruptedException {
        List<String> arguments = new ArrayList<>();
        int width = DEFAULT_WIDTH;
        for (String arg : args) {
            if (arg.startsWith("--width=")) {
                width = parseWidth(arg.substring("--width=".length()));
            } else if (arg.startsWith("--")) {
                throw new UsageException("Unknown option: " + arg);
            } else {
                arguments.add(arg);
            }
        }
        String command = arguments.isEmpty() ? "" : arguments.remove(0);
        switch (command) {
            case "render" -> {
                checkCount(arguments, 2, "render needs a page and the name of the picture.");
                render(Path.of(arguments.get(0)), Path.of(arguments.get(1)), width);
                return true;
            }
            case "boxes" -> {
                checkCount(arguments, 1, "boxes needs one page.");
                out.print(BoxPrinter.print(layOut(Path.of(arguments.get(0)), width)));
                return true;
            }
            case "compare" -> {
                checkCount(arguments, 2, "compare needs a folder with pages and a folder for the report.");
                return Comparison.run(Path.of(arguments.get(0)), Path.of(arguments.get(1)), width, out);
            }
            case "" -> throw new UsageException("No command given.");
            default -> throw new UsageException("Unknown command: " + command);
        }
    }

    private static int parseWidth(String text) throws UsageException {
        if (text.matches("[0-9]{1,4}")) {
            int width = Integer.parseInt(text);
            if (width >= 1 && width <= MAX_WIDTH) {
                return width;
            }
        }
        throw new UsageException("The width must be a number from 1 to " + MAX_WIDTH + ", not \"" + text + "\".");
    }

    private static void checkCount(List<String> arguments, int count, String message) throws UsageException {
        if (arguments.size() != count) {
            throw new UsageException(message);
        }
    }

    private static void render(Path page, Path picture, int width) throws IOException {
        PngFile.write(Painter.paint(layOut(page, width), width), picture);
    }

    private static BlockBox layOut(Path page, int width) throws IOException {
        return BlockLayout.layOut(HtmlParser.parse(HtmlFile.read(page)), PageFiles.nextTo(page), width);
    }
}
