package pageengine.compare;

import java.util.List;

/**
 * What came out for one page.
 *
 * @param differentPixels the share of pixels that are not the same, from 0 to 1
 * @param misplaced the blocks that are more than {@link #ALLOWED_DISTANCE} away from where Chrome puts them
 * @param largestDistance of all blocks, in pixels
 * @param problem why the blocks could not be compared, or null
 */
record PageResult(String name, double differentPixels, int blocks, List<MisplacedBlock> misplaced, double largestDistance,
        String problem) {

    static final double ALLOWED_DISTANCE = 1;

    /** @param chrome null if Chrome does not show the element */
    record MisplacedBlock(String element, Box engine, Box chrome) {
    }

    static String summary(List<PageResult> results) {
        long good = results.stream().filter(PageResult::isGood).count();
        return "On %d of %d pages, all blocks are at most %.0f px away from where Chrome puts them.".formatted(
                good, results.size(), ALLOWED_DISTANCE);
    }

    boolean isGood() {
        return problem == null && misplaced.isEmpty();
    }
}
