package com.flansmod.warforge.api.modularui;

final class PlatePaint {
    interface Filler {
        void fill(int x0, int y0, int x1, int y1, int argb);
    }

    private static final int SPREAD = 9;
    private static final int BRUSH = 9;
    private static final int BRUSH_SEGMENT = 7;
    private static final int RIVET_INSET = 5;
    private static final int RIVET_MIN = 16;
    private static final int RIVET_LIGHT = 0xFFEBDBB2;

    private PlatePaint() {
    }

    static void paint(Filler g, int x, int y, int w, int h, int fill, int ring, int dark) {
        paint(g, x, y, w, h, fill, ring, dark, false);
    }

    /** textured: vertical +-SPREAD gradient, brushed streaks, corner rivets (w,h >= RIVET_MIN). */
    static void paint(Filler g, int x, int y, int w, int h, int fill, int ring, int dark, boolean textured) {
        int cut = Math.min(WarForgeUiTheme.PLATE_CUT, Math.min(w, h) / 2);
        int light = WarForgeUiTheme.BEVEL_LIGHT;
        for (int r = 0; r < h; r++) {
            int left = r < cut ? cut - r : 0;
            int rowFromBottom = h - 1 - r;
            int right = rowFromBottom < cut ? cut - rowFromBottom : 0;
            int x0 = x + left;
            int x1 = x + w - right;
            int row = y + r;
            g.fill(x0, row, x1, row + 1, ring);
            if (r == 1) {
                g.fill(x0 + 1, row, x1 - 1, row + 1, light);
            } else if (r == h - 2) {
                g.fill(x0 + 1, row, x1 - 1, row + 1, dark);
            } else {
                if (textured) {
                    int cx = x0 + 1;
                    while (cx < x1 - 1) {
                        int next = Math.min(x1 - 1, cx + BRUSH_SEGMENT - Math.floorMod(cx - x + 2 * r, BRUSH_SEGMENT));
                        g.fill(cx, row, next, row + 1, shade(fill, cx - x, r, h));
                        cx = next;
                    }
                } else {
                    g.fill(x0 + 1, row, x1 - 1, row + 1, fill);
                }
                g.fill(x0 + 1, row, x0 + 2, row + 1, light);
                g.fill(x1 - 2, row, x1 - 1, row + 1, dark);
            }
        }
        if (textured && w >= RIVET_MIN && h >= RIVET_MIN) {
            int[] xs = {RIVET_INSET, w - RIVET_INSET - 1};
            int[] ys = {RIVET_INSET, h - RIVET_INSET - 1};
            for (int rx : xs) {
                for (int ry : ys) {
                    g.fill(x + rx, y + ry, x + rx + 1, y + ry + 1, mix(shade(fill, rx, ry, h), RIVET_LIGHT, .45f));
                    g.fill(x + rx + 1, y + ry + 1, x + rx + 2, y + ry + 2, mix(shade(fill, rx + 1, ry + 1, h), 0xFF000000, .55f));
                }
            }
        }
    }

    private static int shade(int fill, int lx, int ly, int h) {
        float gradient = SPREAD * (1f - 2f * ly / (h - 1));
        float noise = (hash(0, ly) - .5f) * BRUSH * 1.7f
                + (hash(Math.floorDiv(lx + ly * 2, BRUSH_SEGMENT), ly + 31) - .5f) * BRUSH * 1.3f;
        int n = Math.round(gradient + noise);
        return fill & 0xFF000000 | clamp((fill >> 16 & 0xFF) + n) << 16 | clamp((fill >> 8 & 0xFF) + n) << 8 | clamp((fill & 0xFF) + n);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
        int g = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return a & 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static float hash(int x, int y) {
        int h = (x * 374761393 + y * 668265263) ^ 0x5bd1e995;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFFFFFFL) / 4294967295f;
    }
}
