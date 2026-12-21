package com.flansmod.warforge.client.journeymap;

import com.flansmod.warforge.Tags;
import com.flansmod.warforge.client.ClientFactionMap;
import com.flansmod.warforge.client.render.Images;
import com.mojang.blaze3d.platform.NativeImage;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.display.DisplayType;
import journeymap.api.v2.client.display.ImageOverlay;
import journeymap.api.v2.client.model.MapImage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** One image overlay per 32x32-chunk region, rebuilt at most once per {@link #REBUILD_DELAY_MS} after changes. */
@ParametersAreNonnullByDefault
public class FactionTerrainLayer implements ClientFactionMap.Listener {
    private static final Logger LOGGER = LogManager.getLogger(Tags.MODNAME);
    private static final int REGION_CHUNKS = 1 << ClientFactionMap.REGION_SHIFT;
    private static final int REGION_BLOCKS = REGION_CHUNKS * 16;
    private static final long REBUILD_DELAY_MS = 1000;
    private static final int DISPLAY_ORDER = -100;

    private record RegionKey(ResourceKey<Level> dim, int x, int z) {
    }

    private final Map<RegionKey, ImageOverlay> overlays = new HashMap<>();
    private final Set<RegionKey> dirty = new HashSet<>();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "WarForge Faction Map");
        thread.setDaemon(true);
        return thread;
    });
    private IClientAPI jmAPI;

    void attach(IClientAPI jmClientApi) {
        this.jmAPI = jmClientApi;
        ClientFactionMap.addListener(this);
    }

    @Override
    public void onChunk(ResourceKey<Level> dim, int x, int z) {
        RegionKey region = new RegionKey(dim, x >> ClientFactionMap.REGION_SHIFT, z >> ClientFactionMap.REGION_SHIFT);
        Minecraft.getInstance().execute(() -> {
            if (dirty.add(region) && dirty.size() == 1) {
                timer.schedule(() -> Minecraft.getInstance().execute(this::rebuildDirty), REBUILD_DELAY_MS, TimeUnit.MILLISECONDS);
            }
        });
    }

    @Override
    public void onCleared() {
        Minecraft.getInstance().execute(() -> {
            dirty.clear();
            overlays.clear();
            jmAPI.removeAll(Tags.MODID, DisplayType.Image);
        });
    }

    private void rebuildDirty() {
        Set<RegionKey> regions = new HashSet<>(dirty);
        dirty.clear();
        for (RegionKey region : regions) {
            ImageOverlay old = overlays.remove(region);
            if (old != null) {
                jmAPI.remove(old);
            }
            ImageOverlay overlay = build(region);
            if (overlay == null) {
                continue;
            }
            try {
                jmAPI.show(overlay);
                overlays.put(region, overlay);
            } catch (Exception e) {
                LOGGER.error("Failed to show faction map region {}", region, e);
            }
        }
    }

    private static ImageOverlay build(RegionKey region) {
        NativeImage image = new NativeImage(REGION_BLOCKS, REGION_BLOCKS, true);
        boolean any = false;
        for (int cz = 0; cz < REGION_CHUNKS; cz++) {
            for (int cx = 0; cx < REGION_CHUNKS; cx++) {
                byte[] pixels = ClientFactionMap.pixels(region.dim, region.x * REGION_CHUNKS + cx, region.z * REGION_CHUNKS + cz);
                if (pixels == null) {
                    continue;
                }
                any = true;
                for (int pz = 0; pz < 16; pz++) {
                    for (int px = 0; px < 16; px++) {
                        Images.setPixelABGR(image, cx * 16 + px, cz * 16 + pz, MapColor.getColorFromPackedId(pixels[px + pz * 16] & 0xFF));
                    }
                }
            }
        }
        if (!any) {
            image.close();
            return null;
        }
        int west = region.x * REGION_BLOCKS;
        int north = region.z * REGION_BLOCKS;
        ImageOverlay overlay = new ImageOverlay(Tags.MODID, new BlockPos(west, 0, north),
                new BlockPos(west + REGION_BLOCKS, 0, north + REGION_BLOCKS), new MapImage(image).setOpacity(1f));
        overlay.setDimension(region.dim).setOverlayGroupName("WarForge Faction Map").setDisplayOrder(DISPLAY_ORDER);
        return overlay;
    }
}
