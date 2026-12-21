package com.flansmod.warforge.api.modularui;

import com.lowdragmc.lowdraglib2.gui.texture.TransformTexture;
import net.minecraft.client.gui.GuiGraphics;

final class PlateTexture extends TransformTexture {
    private final int fill;
    private final int ring;
    private final int dark;

    private final boolean textured;

    PlateTexture(int fill, int ring, int dark) {
        this(fill, ring, dark, false);
    }

    PlateTexture(int fill, int ring, int dark, boolean textured) {
        this.fill = fill;
        this.ring = ring;
        this.dark = dark;
        this.textured = textured;
    }

    @Override
    protected void drawInternal(GuiGraphics graphics, float mouseX, float mouseY, float x, float y,
                                float width, float height, float partialTicks) {
        PlatePaint.paint(graphics::fill, Math.round(x), Math.round(y), Math.round(width), Math.round(height),
                fill, ring, dark, textured);
    }
}
