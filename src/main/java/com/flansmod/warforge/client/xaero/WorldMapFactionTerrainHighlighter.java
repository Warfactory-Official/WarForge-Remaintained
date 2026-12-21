package com.flansmod.warforge.client.xaero;

import com.flansmod.warforge.client.ClientFactionMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.highlight.AbstractHighlighter;

import java.util.List;

public class WorldMapFactionTerrainHighlighter extends AbstractHighlighter {
    public WorldMapFactionTerrainHighlighter() {
        super(true);
    }

    @Override
    public int calculateRegionHash(ResourceKey<Level> dim, int regionX, int regionZ) {
        return ClientFactionMap.regionRevision(dim, regionX, regionZ);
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
    public Component getBlockHighlightSubtleTooltip(ResourceKey<Level> dim, int blockX, int blockZ) {
        return null;
    }

    @Override
    public Component getBlockHighlightBluntTooltip(ResourceKey<Level> dim, int blockX, int blockZ) {
        return null;
    }

    @Override
    public void addMinimapBlockHighlightTooltips(List<Component> list, ResourceKey<Level> dim, int blockX, int blockZ, int width) {
    }
}
