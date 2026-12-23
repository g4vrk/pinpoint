package com.g4vrk.pinpoint.ui.kit;

import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import org.jetbrains.annotations.NotNull;

/**
 * Reads the SVG path grammar, including arcs with glued flags, into a Java2D path.
 */
final class PathReader {

    private final String data;
    private int at;
    private double x;
    private double y;
    private double startX;
    private double startY;
    private double controlX;
    private double controlY;

    PathReader(final @NotNull String data) {

        this.data = data;

    }

    void append(final @NotNull Path2D path) {

        char command = 'M';
        char previous = ' ';
        while (more()) {
            if (Character.isLetter(data.charAt(at))) {
                command = data.charAt(at++);
            } else if (command == 'M' || command == 'm') {
                command = command == 'M' ? 'L' : 'l';
            }
            final boolean relative = Character.isLowerCase(command);
            final double baseX = relative ? x : 0;
            final double baseY = relative ? y : 0;
            final char kind = Character.toUpperCase(command);
            switch (kind) {
                case 'M' -> {
                    move(baseX + number(), baseY + number());
                    startX = x;
                    startY = y;
                    path.moveTo(x, y);
                }
                case 'L' -> line(path, baseX + number(), baseY + number());
                case 'H' -> line(path, baseX + number(), y);
                case 'V' -> line(path, x, baseY + number());
                case 'C', 'S' -> {
                    final boolean smooth = kind == 'S';
                    final double firstX = !smooth ? baseX + number() : "CS".indexOf(previous) >= 0 ? 2 * x - controlX : x;
                    final double firstY = !smooth ? baseY + number() : "CS".indexOf(previous) >= 0 ? 2 * y - controlY : y;
                    controlX = baseX + number();
                    controlY = baseY + number();
                    move(baseX + number(), baseY + number());
                    path.curveTo(firstX, firstY, controlX, controlY, x, y);
                }
                case 'Q', 'T' -> {
                    final boolean smooth = kind == 'T';
                    controlX = !smooth ? baseX + number() : "QT".indexOf(previous) >= 0 ? 2 * x - controlX : x;
                    controlY = !smooth ? baseY + number() : "QT".indexOf(previous) >= 0 ? 2 * y - controlY : y;
                    move(baseX + number(), baseY + number());
                    path.quadTo(controlX, controlY, x, y);
                }
                case 'A' -> {
                    final double radiusX = Math.abs(number());
                    final double radiusY = Math.abs(number());
                    final double turn = Math.toRadians(number());
                    final boolean large = flag();
                    final boolean sweep = flag();
                    arc(path, radiusX, radiusY, turn, large, sweep, baseX + number(), baseY + number());
                }
                case 'Z' -> {
                    path.closePath();
                    move(startX, startY);
                }
                default -> throw new IllegalArgumentException("Unsupported path command " + command);
            }
            previous = kind;
        }

    }

    private void move(final double nextX, final double nextY) {

        x = nextX;
        y = nextY;

    }

    private void line(final @NotNull Path2D path, final double nextX, final double nextY) {

        move(nextX, nextY);
        path.lineTo(x, y);

    }

    /**
     * Endpoint to centre conversion from the SVG specification, appendix B.2.4.
     */
    private void arc(
            final @NotNull Path2D path,
            final double width,
            final double height,
            final double turn,
            final boolean large,
            final boolean sweep,
            final double endX,
            final double endY
    ) {

        if (width == 0 || height == 0) {
            line(path, endX, endY);
            return;
        }
        final double cos = Math.cos(turn);
        final double sin = Math.sin(turn);
        final double halfX = (cos * (x - endX) + sin * (y - endY)) / 2;
        final double halfY = (cos * (y - endY) - sin * (x - endX)) / 2;
        final double grow = Math.sqrt(Math.max(1, halfX * halfX / (width * width) + halfY * halfY / (height * height)));
        final double rx = width * grow;
        final double ry = height * grow;
        final double weight = rx * rx * halfY * halfY + ry * ry * halfX * halfX;
        final double factor = (large == sweep ? -1 : 1) * Math.sqrt(Math.max(0, weight == 0 ? 0 : (rx * rx * ry * ry - weight) / weight));
        final double middleX = factor * rx * halfY / ry;
        final double middleY = -factor * ry * halfX / rx;
        final double from = Math.toDegrees(Math.atan2((halfY - middleY) / ry, (halfX - middleX) / rx));
        final double to = Math.toDegrees(Math.atan2((-halfY - middleY) / ry, (-halfX - middleX) / rx));
        double extent = to - from;
        if (sweep && extent < 0) {
            extent += 360;
        } else if (!sweep && extent > 0) {
            extent -= 360;
        }
        final AffineTransform place = AffineTransform.getTranslateInstance(
                cos * middleX - sin * middleY + (x + endX) / 2, sin * middleX + cos * middleY + (y + endY) / 2);
        place.rotate(turn);
        path.append(place.createTransformedShape(new Arc2D.Double(-rx, -ry, 2 * rx, 2 * ry, -from, -extent, Arc2D.OPEN)), true);
        move(endX, endY);

    }

    private boolean more() {

        while (at < data.length() && (Character.isWhitespace(data.charAt(at)) || data.charAt(at) == ',')) {
            at++;
        }
        return at < data.length();

    }

    private boolean flag() {

        more();
        return data.charAt(at++) == '1';

    }

    private double number() {

        more();
        final int start = at;
        boolean dot = false;
        while (at < data.length()) {
            final char symbol = data.charAt(at);
            final boolean sign = (symbol == '-' || symbol == '+') && (at == start || Character.toLowerCase(data.charAt(at - 1)) == 'e');
            final boolean exponent = Character.toLowerCase(symbol) == 'e' && at > start;
            if (!Character.isDigit(symbol) && !sign && !exponent && (symbol != '.' || dot)) {
                break;
            }
            dot |= symbol == '.';
            at++;
        }
        return Double.parseDouble(data.substring(start, at));

    }

}
