package com.flansmod.warforge.api.modularui;

import com.lowdragmc.lowdraglib2.gui.texture.TransformTexture;
import com.lowdragmc.lowdraglib2.gui.texture.rendering.GuiTextureRendererRegistry;
import com.lowdragmc.lowdraglib2.gui.texture.rendering.TransformTextureRenderer;

final class PlateTexture extends TransformTexture {
    static {
        GuiTextureRendererRegistry.register(PlateTexture.class, (texture, ctx, x, y, w, h) ->
                TransformTextureRenderer.draw(texture, ctx, x, y, w, h, (t, c, dx, dy, dw, dh) ->
                        PlatePaint.paint(c.graphics::fill, Math.round(dx), Math.round(dy), Math.round(dw), Math.round(dh),
                                t.fill, t.ring, t.dark)));
    }

    private final int fill;
    private final int ring;
    private final int dark;

    PlateTexture(int fill, int ring, int dark) {
        this.fill = fill;
        this.ring = ring;
        this.dark = dark;
    }
}
