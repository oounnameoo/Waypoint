package com.example.waypoint;

import org.bukkit.map.MapCanvas;

import java.util.HashMap;
import java.util.Map;

/**
 * A tiny 3x5 pixel bitmap font for drawing simple text (coordinates,
 * cardinal directions) onto a map canvas. Supports digits, a minus sign,
 * a comma, X/Y/Z, and N/S/E/W. Unsupported characters render as blank space.
 */
public final class PixelFont {

    private static final int GLYPH_WIDTH = 3;
    private static final int GLYPH_HEIGHT = 5;
    private static final int CHAR_SPACING = 1;

    // Each glyph is 5 rows of 3 bits (bit 2 = leftmost pixel of the row)
    private static final Map<Character, int[]> GLYPHS = new HashMap<>();

    static {
        put('0', 0b111, 0b101, 0b101, 0b101, 0b111);
        put('1', 0b010, 0b110, 0b010, 0b010, 0b111);
        put('2', 0b111, 0b001, 0b111, 0b100, 0b111);
        put('3', 0b111, 0b001, 0b111, 0b001, 0b111);
        put('4', 0b101, 0b101, 0b111, 0b001, 0b001);
        put('5', 0b111, 0b100, 0b111, 0b001, 0b111);
        put('6', 0b111, 0b100, 0b111, 0b101, 0b111);
        put('7', 0b111, 0b001, 0b001, 0b001, 0b001);
        put('8', 0b111, 0b101, 0b111, 0b101, 0b111);
        put('9', 0b111, 0b101, 0b111, 0b001, 0b111);
        put('-', 0b000, 0b000, 0b111, 0b000, 0b000);
        put(',', 0b000, 0b000, 0b000, 0b010, 0b100);
        put('X', 0b101, 0b101, 0b010, 0b101, 0b101);
        put('Y', 0b101, 0b101, 0b010, 0b010, 0b010);
        put('Z', 0b111, 0b001, 0b010, 0b100, 0b111);
        put('N', 0b101, 0b111, 0b111, 0b111, 0b101);
        put('S', 0b111, 0b100, 0b111, 0b001, 0b111);
        put('E', 0b111, 0b100, 0b111, 0b100, 0b111);
        put('W', 0b101, 0b101, 0b101, 0b111, 0b101);
        put(' ', 0b000, 0b000, 0b000, 0b000, 0b000);
    }

    private static void put(char c, int... rows) {
        GLYPHS.put(c, rows);
    }

    /**
     * Draws text starting at (x, y) as the top-left corner of the first
     * character. Characters without a defined glyph render as blank space.
     */
    public static void drawText(MapCanvas canvas, int x, int y, String text, byte color) {
        int cursorX = x;
        for (char c : text.toUpperCase().toCharArray()) {
            int[] glyph = GLYPHS.getOrDefault(c, GLYPHS.get(' '));
            for (int row = 0; row < GLYPH_HEIGHT; row++) {
                int bits = glyph[row];
                for (int col = 0; col < GLYPH_WIDTH; col++) {
                    if ((bits & (1 << (GLYPH_WIDTH - 1 - col))) != 0) {
                        int px = cursorX + col;
                        int py = y + row;
                        if (px >= 0 && px < 128 && py >= 0 && py < 128) {
                            canvas.setPixel(px, py, color);
                        }
                    }
                }
            }
            cursorX += GLYPH_WIDTH + CHAR_SPACING;
        }
    }

    private PixelFont() {
    }
}
