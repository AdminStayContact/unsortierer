package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;

/** Shared by Minecraft and the headless preview. All log data is fictional. */
public final class MatrixRenderer {
    public interface Canvas {
        void fill(int x1, int y1, int x2, int y2, int argb);
        void text(String text, int x, int y, int argb);
        int width(String text);
        int lineHeight();
    }
    private static final String GLYPHS = "01ABCDEFGHIJKLMNOPQRSTUVWXYZ#$%+=<>";
    private static final String[] FILES = {
        "C:\\Windows\\Temp\\chaos_cache.dat", "C:\\System\\qomenx_core.dll",
        "C:\\Users\\Player\\Desktop\\diamanten.txt", "C:\\Matrix\\hotbar_map.bin",
        "C:\\ProgramData\\meister_protocol.sys", "C:\\Users\\Player\\Documents\\geheime_truhen.dat",
        "C:\\Windows\\Temp\\rickroll_buffer.tmp", "C:\\Chaos\\inventory_index.dat"
    };
    private MatrixRenderer() { }

    public static void render(Canvas c, int width, int height, long elapsed, long seed, boolean updating) {
        if (width < 64 || height < 64 || elapsed < 0 || elapsed >= VisualEffects.MATRIX_MILLIS) return;
        double fade = Math.min(1, elapsed / 350.0) * Math.min(1, (VisualEffects.MATRIX_MILLIS - elapsed) / 700.0);
        c.fill(0, 0, width, height, color(0xD0000603, fade));
        int columns = Math.min(80, Math.max(8, width / 10));
        double gap = width / (double) columns;
        int step = Math.max(9, c.lineHeight());
        for (int col = 0; col < columns; col++) {
            long column = hash(seed + col * 7919L);
            int speed = 25 + (int) Math.floorMod(column, 60);
            int head = (int) ((elapsed * speed / 1000 + Math.floorMod(column >>> 8, height + 200)) % (height + 200)) - 40;
            for (int tail = 0; tail < 18; tail++) {
                int y = head - tail * step;
                if (y < 0 || y + c.lineHeight() > height) continue;
                int x = Math.min(width - 7, (int) (col * gap));
                long glyph = hash(column + tail * 31L + elapsed / 120);
                String symbol = String.valueOf(GLYPHS.charAt((int) Math.floorMod(glyph, GLYPHS.length())));
                int alpha = (int) (fade * (tail == 0 ? 240 : Math.max(18, 175 - tail * 9)));
                c.text(symbol, x, y, (alpha << 24) | (tail == 0 ? 0xC6FFD6 : 0x00C750));
            }
        }
        int pw = Math.min(520, width - 16), ph = Math.min(236, height - 16);
        int x = (width - pw) / 2, y = (height - ph) / 2;
        c.fill(x - 1, y - 1, x + pw + 1, y + ph + 1, color(0xFF1FBA63, fade));
        c.fill(x, y, x + pw, y + ph, color(0xF2000D07, fade));
        c.fill(x, y, x + pw, y + 4, color(0xFF61FF98, fade));
        int line = c.lineHeight() + 2, textWidth = pw - 20;
        int ty = y + 12;
        boolean reveal = elapsed >= 15_000;
        String title = reveal ? "NUR EIN PRANK :D" : "xQomenx-Virus übernimmt Windows-PC ...";
        for (String part : wrap(c, title, textWidth)) {
            c.text(part, x + 10, ty, color(0xFFE0FFEC, fade));
            ty += line;
        }
        ty += 3;
        String status = reveal ? "Deine Dateien wurden nicht angefasst."
                : elapsed < 2_000 ? "[ CONNECTING ] Ziel erfasst ..." : "[ ACCESS GRANTED ] Datenkanal aktiv";
        c.text(fit(c, status, textWidth), x + 10, ty, color(0xFF64F89D, fade));
        ty += line + 8;
        int barY = y + ph - 29;
        int rows = Math.max(0, Math.min(10, (barY - 5 - ty) / line));
        long counter = elapsed / 80;
        for (int row = 0; row < rows; row++) {
            long n = Math.max(0, counter - rows + row);
            long data = hash(seed ^ n * 65537);
            String text;
            if (reveal) {
                text = switch (row) {
                    case 0 -> "> xQomenx hat die Show beendet.";
                    case 1 -> "> Alles nur eine Minecraft-Animation.";
                    case 2 -> updating ? "> Updatequelle wird geprüft ..." : "> Zurück zu deinen Klötzchen.";
                    default -> "  [ SIMULATION COMPLETE ]";
                };
            } else {
                String file = FILES[(int) Math.floorMod(data, FILES.length)];
                text = String.format("[%06X] %s  [%02d%%]", data & 0xFFFFFF, file, Math.floorMod(data >>> 16, 100));
            }
            c.text(fit(c, text, textWidth), x + 10, ty + row * line, color(0xFF29DD79, fade));
        }
        double progress = Math.min(1, elapsed / 15_000.0);
        c.fill(x + 10, barY, x + pw - 10, barY + 5, color(0xFF103A24, fade));
        c.fill(x + 10, barY, x + 10 + (int) ((pw - 20) * progress), barY + 5, color(0xFF4AFF97, fade));
        String footer = reveal ? "MATRIX // SHOW ENDE" : "QOMENX // " + (int) (progress * 100) + "%  // " + (updating ? "UPDATE-SEQUENZ" : "CHAOS-SEQUENZ");
        c.text(fit(c, footer, textWidth), x + 10, barY + 10, color(0xFF8FBBA2, fade));
    }

    public static void master(Canvas c, int width, int height) {
        if (width < 80 || height < 40) return;
        int w = Math.min(182, width - 24), x = (width - w) / 2;
        String title = fit(c, "xQomenx - dein Meister", width - 16);
        c.text(title, (width - c.width(title)) / 2, 8, 0xFFF0DBFF);
        c.fill(x - 1, 21, x + w + 1, 28, 0xFF160F24);
        c.fill(x, 22, x + w, 27, 0xFF552C75);
        c.fill(x, 22, x + w - 2, 25, 0xFFD25AFF);
        c.fill(x, 25, x + w - 2, 27, 0xFF8D32BC);
        for (int tick = 1; tick < 10; tick++) c.fill(x + w * tick / 10, 22, x + w * tick / 10 + 1, 27, 0xFF70228F);
    }

    private static int color(int color, double opacity) {
        return ((int) ((color >>> 24) * opacity) << 24) | (color & 0xFFFFFF);
    }
    private static long hash(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }
    private static String fit(Canvas c, String text, int width) {
        if (c.width(text) <= width) return text;
        int end = text.length();
        while (end > 0 && c.width(text.substring(0, end) + "...") > width) end--;
        return text.substring(0, end) + "...";
    }
    private static List<String> wrap(Canvas c, String text, int width) {
        List<String> lines = new ArrayList<>();
        while (c.width(text) > width) {
            int cut = text.lastIndexOf(' ');
            while (cut > 0 && c.width(text.substring(0, cut)) > width) cut = text.lastIndexOf(' ', cut - 1);
            if (cut < 1) { lines.add(fit(c, text, width)); return lines; }
            lines.add(text.substring(0, cut));
            text = text.substring(cut + 1);
        }
        lines.add(text);
        return lines;
    }
}
