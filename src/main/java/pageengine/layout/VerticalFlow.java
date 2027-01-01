package pageengine.layout;

import java.util.ArrayList;
import java.util.List;

/**
 * The position down the page while blocks are laid out one after the other. Margins that touch each other are collected, and
 * only count once something comes that separates them: a border, padding, text, or a height.
 */
final class VerticalFlow {

    private double y;
    private double largestMargin;
    private double mostNegativeMargin;
    /** Blocks that have started, but whose top edge the collected margins can still move. */
    private final List<BlockBox> waiting = new ArrayList<>();

    void addMargin(double margin) {
        largestMargin = Math.max(largestMargin, margin);
        mostNegativeMargin = Math.min(mostNegativeMargin, margin);
    }

    void startBlock(BlockBox block) {
        waiting.add(block);
    }

    /** Applies the collected margins and returns the position after them. */
    double applyMargins() {
        y = positionAfterMargins();
        dropMargins();
        placeWaitingBlocks();
        return y;
    }

    void dropMargins() {
        largestMargin = 0;
        mostNegativeMargin = 0;
    }

    /** Places blocks without any content, while their margins go on to collapse with what follows. */
    void placeWaitingBlocks() {
        double top = positionAfterMargins();
        waiting.forEach(block -> block.placeTop(top));
        waiting.clear();
    }

    private double positionAfterMargins() {
        return y + largestMargin + mostNegativeMargin;
    }

    double y() {
        return y;
    }

    void moveTo(double newY) {
        y = newY;
    }
}
