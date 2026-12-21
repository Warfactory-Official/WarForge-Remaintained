package com.flansmod.warforge.client;

import com.flansmod.warforge.common.network.PacketFactionMapChunks;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Main thread writes; Xaero map threads and the JourneyMap layer read. */
public final class ClientFactionMap {
    public static final int REGION_SHIFT = 5;

    public interface Listener {
        void onChunk(ResourceKey<Level> dim, int x, int z);

        void onCleared();
    }

    private static final class Region {
        volatile int count;
        volatile int revision;
    }

    private static final class Dim {
        final Map<Long, byte[]> chunks = new ConcurrentHashMap<>();
        final Map<Long, Region> regions = new ConcurrentHashMap<>();
    }

    private static final Map<ResourceKey<Level>, Dim> DIMS = new ConcurrentHashMap<>();
    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private ClientFactionMap() {
    }

    public static long key(int x, int z) {
        return (long) x & 0xFFFFFFFFL | (long) z << 32;
    }

    public static void apply(PacketFactionMapChunks packet) {
        if (packet.reset) {
            clear();
            return;
        }
        Dim dim = DIMS.computeIfAbsent(packet.dim, d -> new Dim());
        for (PacketFactionMapChunks.Chunk chunk : packet.chunks) {
            byte[] old = dim.chunks.put(key(chunk.x(), chunk.z()), chunk.pixels());
            Region region = dim.regions.computeIfAbsent(key(chunk.x() >> REGION_SHIFT, chunk.z() >> REGION_SHIFT), r -> new Region());
            if (old == null) {
                region.count++;
            }
            region.revision++;
            for (Listener listener : LISTENERS) {
                listener.onChunk(packet.dim, chunk.x(), chunk.z());
            }
        }
    }

    public static void clear() {
        DIMS.clear();
        for (Listener listener : LISTENERS) {
            listener.onCleared();
        }
    }

    public static void addListener(Listener listener) {
        LISTENERS.add(listener);
        for (Map.Entry<ResourceKey<Level>, Dim> dim : DIMS.entrySet()) {
            for (Long key : dim.getValue().chunks.keySet()) {
                listener.onChunk(dim.getKey(), (int) (long) key, (int) (key >> 32));
            }
        }
    }

    /** Any thread; null => chunk unknown. */
    public static byte[] pixels(ResourceKey<Level> dim, int x, int z) {
        Dim d = DIMS.get(dim);
        return d == null ? null : d.chunks.get(key(x, z));
    }

    /** Any thread. */
    public static boolean regionHasChunks(ResourceKey<Level> dim, int regionX, int regionZ) {
        Dim d = DIMS.get(dim);
        Region region = d == null ? null : d.regions.get(key(regionX, regionZ));
        return region != null && region.count > 0;
    }

    /** Any thread. */
    public static int regionRevision(ResourceKey<Level> dim, int regionX, int regionZ) {
        Dim d = DIMS.get(dim);
        Region region = d == null ? null : d.regions.get(key(regionX, regionZ));
        return region == null ? 0 : region.revision;
    }
}
