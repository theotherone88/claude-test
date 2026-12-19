package com.example.springapp.pdf;

import org.apache.pdfbox.pdmodel.PDPageContentStream;

import java.awt.Color;
import java.io.IOException;
import java.util.List;

/**
 * Draws the bank's logo, an original cartoon portrait of Margaret Thatcher (swept-back hair, pearls,
 * blue suit) in a gold-ringed disc, as PDF vector paths. The shapes are copied from
 * frontend/public/logo.svg, which uses only what this class understands: absolute M, L, C and Z
 * path commands, circles and ellipses, all in a 48x48 box with y pointing down. Change both together.
 */
final class LogoPainter {

    private static final Color DISC = rgb(0xF7F1E3);
    private static final Color RING = rgb(0xC9A227);
    private static final Color PEARL = Color.WHITE;
    private static final Color PEARL_EDGE = rgb(0xA8A8A8);

    private sealed interface Shape permits Path, Ellipse {
    }

    /** SVG path data, filled and/or stroked; a null colour means none. */
    private record Path(String d, Color fill, Color stroke, float width) implements Shape {
    }

    private record Ellipse(float cx, float cy, float rx, float ry, Color fill, Color stroke, float width)
            implements Shape {
    }

    /** Everything inside the disc, back to front, clipped to a circle of radius 22. */
    private static final List<Shape> PORTRAIT = List.of(
            // suit, blouse, lapels, neck
            new Path("M6 48 C6 38.5 13 34.6 24 34.6 C35 34.6 42 38.5 42 48 Z", rgb(0x1F4FA3), null, 0),
            new Path("M19.6 34.8 L24 41.5 L28.4 34.8 Z", Color.WHITE, null, 0),
            new Path("M19.6 34.8 L15.6 41 M28.4 34.8 L32.4 41", null, rgb(0x163A7A), 1f),
            new Path("M21 28 L27 28 L27 35.2 C25.5 36.4 22.5 36.4 21 35.2 Z", rgb(0xEBB896), null, 0),
            // face and hair
            new Ellipse(24, 22, 6.2f, 7.6f, rgb(0xF4CDB0), null, 0),
            new Path("M14.4 25.5 C11.4 12.4 17.2 5.8 24.8 5.8 C32.8 5.8 37.2 11.8 34.2 25 C33.6 20.2 31.8 16.4 28.6 14.8 "
                    + "C25.6 15.8 21.2 16.8 18.2 16.6 C16.8 19.2 15.4 22.2 14.4 25.5 Z", rgb(0xB98B52), null, 0),
            new Path("M17.4 13.8 C20.4 10 26.8 9.2 32.2 12.6 M19.4 16 C22.6 13.2 28 12.6 31.4 15.2",
                    null, rgb(0xDDB679), 1.1f),
            // eyes, brows, smile
            new Ellipse(21.6f, 22.4f, 0.75f, 0.95f, rgb(0x2B2B2B), null, 0),
            new Ellipse(26.4f, 22.4f, 0.75f, 0.95f, rgb(0x2B2B2B), null, 0),
            new Path("M20.2 20.4 C21 19.8 22.2 19.8 22.9 20.3 M25.1 20.3 C25.8 19.8 27 19.8 27.8 20.4",
                    null, rgb(0x8A6A3E), 0.6f),
            new Path("M21.8 26.2 C23 27.3 25 27.3 26.2 26.2", null, rgb(0xB0283A), 0.9f),
            // pearl necklace and earring
            pearl(20.4f, 35), pearl(22.2f, 36), pearl(24, 36.3f), pearl(25.8f, 36), pearl(27.6f, 35),
            new Ellipse(17.9f, 24.6f, 0.9f, 0.9f, PEARL, PEARL_EDGE, 0.3f));

    private final PDPageContentStream cs;
    private final float x;
    private final float top;
    private final float k;

    private LogoPainter(PDPageContentStream cs, float x, float top, float size) {
        this.cs = cs;
        this.x = x;
        this.top = top;
        this.k = size / 48;
    }

    /** Draws the logo with its top-left corner at {@code (x, top)}, {@code size} points wide and high. */
    static void draw(PDPageContentStream cs, float x, float top, float size) throws IOException {
        new LogoPainter(cs, x, top, size).draw();
    }

    private void draw() throws IOException {
        fill(new Ellipse(24, 24, 23, 23, DISC, null, 0));

        cs.saveGraphicsState();
        ellipsePath(24, 24, 22, 22);
        cs.clip();
        cs.setLineCapStyle(1); // round, like stroke-linecap="round"
        for (Shape shape : PORTRAIT) fill(shape);
        cs.restoreGraphicsState();

        fill(new Ellipse(24, 24, 23, 23, null, RING, 2));
    }

    private void fill(Shape shape) throws IOException {
        Color fill;
        Color stroke;
        float width;
        switch (shape) {
            case Path p -> {
                fill = p.fill();
                stroke = p.stroke();
                width = p.width();
            }
            case Ellipse e -> {
                fill = e.fill();
                stroke = e.stroke();
                width = e.width();
            }
        }
        if (fill != null) {
            trace(shape);
            cs.setNonStrokingColor(fill);
            cs.fill();
        }
        if (stroke != null) {
            trace(shape);
            cs.setStrokingColor(stroke);
            cs.setLineWidth(width * k);
            cs.stroke();
        }
    }

    private void trace(Shape shape) throws IOException {
        switch (shape) {
            case Path p -> path(p.d());
            case Ellipse e -> ellipsePath(e.cx(), e.cy(), e.rx(), e.ry());
        }
    }

    /** Absolute M, L, C and Z only; numbers separated by spaces or commas. */
    private void path(String d) throws IOException {
        String[] t = d.trim().split("[\\s,]+|(?<=[MLCZ])|(?=[MLCZ])");
        int i = 0;
        while (i < t.length) {
            if (t[i].isEmpty()) {
                i++;
                continue;
            }
            switch (t[i++]) {
                case "M" -> cs.moveTo(px(t[i++]), py(t[i++]));
                case "L" -> cs.lineTo(px(t[i++]), py(t[i++]));
                case "C" -> cs.curveTo(px(t[i++]), py(t[i++]), px(t[i++]), py(t[i++]), px(t[i++]), py(t[i++]));
                case "Z" -> cs.closePath();
                default -> throw new IllegalStateException("Unsupported path command in logo: " + t[i - 1]);
            }
        }
    }

    private void ellipsePath(float cx, float cy, float rx, float ry) throws IOException {
        float a = rx * 0.5523f, b = ry * 0.5523f; // bezier handles for a quarter ellipse
        cs.moveTo(px(cx + rx), py(cy));
        cs.curveTo(px(cx + rx), py(cy - b), px(cx + a), py(cy - ry), px(cx), py(cy - ry));
        cs.curveTo(px(cx - a), py(cy - ry), px(cx - rx), py(cy - b), px(cx - rx), py(cy));
        cs.curveTo(px(cx - rx), py(cy + b), px(cx - a), py(cy + ry), px(cx), py(cy + ry));
        cs.curveTo(px(cx + a), py(cy + ry), px(cx + rx), py(cy + b), px(cx + rx), py(cy));
        cs.closePath();
    }

    private float px(String v) { return px(Float.parseFloat(v)); }
    private float py(String v) { return py(Float.parseFloat(v)); }
    private float px(float v) { return x + v * k; }
    private float py(float v) { return top - v * k; }

    private static Ellipse pearl(float cx, float cy) {
        return new Ellipse(cx, cy, 0.95f, 0.95f, PEARL, PEARL_EDGE, 0.3f);
    }

    private static Color rgb(int hex) {
        return new Color(hex);
    }
}
