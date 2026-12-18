package client.feature.support;

import java.awt.*;
import java.awt.font.*;
import java.text.AttributedString;

public final class CellLines {
    private CellLines() {}

    public static void draw(Graphics2D g, String text, int x, int y, int width, int height) {
        FontMetrics fm = g.getFontMetrics();
        int baseline = y + fm.getAscent();
        for (String line : text.split("\\R", -1)) {
            if (line.isEmpty()) {
                baseline += fm.getHeight();
                continue;
            }
            AttributedString value = new AttributedString(line);
            value.addAttribute(TextAttribute.FONT, g.getFont());
            LineBreakMeasurer lines = new LineBreakMeasurer(value.getIterator(), g.getFontRenderContext());
            while (lines.getPosition() < line.length()) {
                if (baseline > y + height) return;
                lines.nextLayout(width).draw(g, x, baseline);
                baseline += fm.getHeight();
            }
        }
    }
}
