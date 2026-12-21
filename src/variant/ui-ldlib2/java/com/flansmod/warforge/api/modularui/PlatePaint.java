package com.flansmod.warforge.api.modularui;

final class PlatePaint {
    interface Filler {
        void fill(int x0, int y0, int x1, int y1, int argb);
    }

    private PlatePaint() {
    }

    static void paint(Filler g, int x, int y, int w, int h, int fill, int ring, int dark) {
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
                g.fill(x0 + 1, row, x1 - 1, row + 1, fill);
                g.fill(x0 + 1, row, x0 + 2, row + 1, light);
                g.fill(x1 - 2, row, x1 - 1, row + 1, dark);
            }
        }
    }
}
