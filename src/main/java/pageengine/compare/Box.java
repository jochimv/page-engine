package pageengine.compare;

/** The position and size of an element. */
record Box(double x, double y, double width, double height) {

    /** Reads four numbers with spaces between them. Returns null for anything else. */
    static Box parse(String text) {
        String[] numbers = text.split(" ");
        if (numbers.length != 4) {
            return null;
        }
        return new Box(Double.parseDouble(numbers[0]), Double.parseDouble(numbers[1]),
                Double.parseDouble(numbers[2]), Double.parseDouble(numbers[3]));
    }

    /** How far the edge that moved most is away from where it is in the other box. */
    double distanceTo(Box other) {
        return Math.max(Math.max(Math.abs(x - other.x), Math.abs(y - other.y)),
                Math.max(Math.abs(x + width - other.x - other.width), Math.abs(y + height - other.y - other.height)));
    }
}
