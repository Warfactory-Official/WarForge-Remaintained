package com.flansmod.warforge.client.xaero;

import com.flansmod.warforge.client.ClientFactionMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.common.minimap.highlight.AbstractHighlighter;
import xaero.hud.minimap.info.render.compile.InfoDisplayCompiler;

public class MinimapFactionTerrainHighlighter extends AbstractHighlighter {
    public MinimapFactionTerrainHighlighter() {
        super(true);
    }

    @Override
    public boolean regionHasHighlights(ResourceKey<Level> dim, int regionX, int regionZ) {
        return ClientFactionMap.regionHasChunks(dim, regionX, regionZ);
    }

    @Override
    public boolean chunkIsHighlit(ResourceKey<Level> dim, int chunkX, int chunkZ) {
        return FactionTerrainColours.known(dim, chunkX, chunkZ);
    }

    @Override
    public int[] getChunkHighlitColor(ResourceKey<Level> dim, int chunkX, int chunkZ) {
        return FactionTerrainColours.fill(resultStore, dim, chunkX, chunkZ) ? resultStore : null;
    }

    @Override
    public void addBlockHighlightTooltips(InfoDisplayCompiler compiler, ResourceKey<Level> dim, int blockX, int blockZ, int width) {
    }
}
