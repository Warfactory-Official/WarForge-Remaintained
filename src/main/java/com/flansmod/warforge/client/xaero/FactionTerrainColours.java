package com.flansmod.warforge.client.xaero;

import com.flansmod.warforge.client.ClientFactionMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;

/** Map threads. */
final class FactionTerrainColours {
    /** Packed map colour -> 0xBBGGRRAA; 0 stays unpainted. */
    private static final int[] XAERO = new int[256];

    static {
        for (int i = 1; i < 256; i++) {
            int abgr = MapColor.getColorFromPackedId(i);
            XAERO[i] = abgr == 0 ? 0 : (abgr >> 16 & 0xFF) << 24 | (abgr >> 8 & 0xFF) << 16 | (abgr & 0xFF) << 8 | 0xFF;
        }
    }

    private FactionTerrainColours() {
    }

    /** false => chunk unknown, store untouched. */
    static boolean fill(int[] store, ResourceKey<Level> dim, int chunkX, int chunkZ) {
        byte[] pixels = ClientFactionMap.pixels(dim, chunkX, chunkZ);
        if (pixels == null) {
            return false;
        }
        for (int i = 0; i < 256; i++) {
            store[i] = XAERO[pixels[i] & 0xFF];
        }
        return true;
    }

    static boolean known(ResourceKey<Level> dim, int chunkX, int chunkZ) {
        return ClientFactionMap.pixels(dim, chunkX, chunkZ) != null;
    }
}
