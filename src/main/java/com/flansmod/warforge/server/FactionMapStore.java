package com.flansmod.warforge.server;

import com.flansmod.warforge.common.WarForgeMod;
import com.flansmod.warforge.common.network.PacketFactionMapChunks;
import com.flansmod.warforge.common.network.SyncQueueHandler;
import com.flansmod.warforge.compat.Ids;
import com.flansmod.warforge.compat.Keys;
import com.flansmod.warforge.compat.Levels;
import com.flansmod.warforge.compat.Nbt;
import com.flansmod.warforge.compat.NbtFiles;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Terrain the members of a faction have walked past: one map-colour byte per column, sampled server-side from loaded
 * chunks around online members, pushed to online members only. Pixel arrays are immutable once published.
 */
public final class FactionMapStore {
    public static final String DIRECTORY = "warforgefactionmap";

    private static final int SAMPLE_INTERVAL_TICKS = 20;
    private static final int SAMPLE_RADIUS = 4;
    private static final int MAX_SAMPLES_PER_MEMBER = 8;
    private static final int RESAMPLE_TICKS = 6000;
    private static final int MAX_CHUNKS_PER_FACTION = 32768;
    private static final int PIXELS = PacketFactionMapChunks.PIXELS;
    private static final int INTS_PER_CHUNK = PIXELS / 4;
    private static final int MAX_WATER_DEPTH = 10;

    private static final class Entry {
        final byte[] pixels;
        int sampledAt;

        Entry(byte[] pixels, int sampledAt) {
            this.pixels = pixels;
            this.sampledAt = sampledAt;
        }
    }

    private record Pending(ResourceKey<Level> dim, long key) {
    }

    private static final class Terrain {
        final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Entry>> dims = new HashMap<>();
        final ArrayDeque<Pending> outbox = new ArrayDeque<>();
        int count;
        boolean dirty;
    }

    private final FactionStorage hub;
    private final Map<UUID, Terrain> byFaction = new HashMap<>();
    private final Set<UUID> removed = new HashSet<>();
    private int ticks;
    private int clock;

    FactionMapStore(FactionStorage hub) {
        this.hub = hub;
    }

    private static long key(int x, int z) {
        return (long) x & 0xFFFFFFFFL | (long) z << 32;
    }

    public void tick() {
        if (++ticks < SAMPLE_INTERVAL_TICKS) {
            return;
        }
        ticks = 0;
        clock += SAMPLE_INTERVAL_TICKS;
        for (ServerPlayer player : WarForgeMod.MC_SERVER.getPlayerList().getPlayers()) {
            Faction faction = hub.registry.getFactionOfPlayer(player.getUUID());
            if (faction != null && player.level() instanceof ServerLevel level) {
                sampleAround(byFaction.computeIfAbsent(faction.getUuid(), id -> new Terrain()), level, player);
            }
        }
        for (Map.Entry<UUID, Terrain> entry : byFaction.entrySet()) {
            if (!entry.getValue().outbox.isEmpty()) {
                flush(entry.getKey(), entry.getValue());
            }
        }
    }

    private void sampleAround(Terrain terrain, ServerLevel level, ServerPlayer player) {
        Long2ObjectOpenHashMap<Entry> chunks = terrain.dims.computeIfAbsent(level.dimension(), d -> new Long2ObjectOpenHashMap<>());
        int centerX = player.blockPosition().getX() >> 4;
        int centerZ = player.blockPosition().getZ() >> 4;
        int budget = MAX_SAMPLES_PER_MEMBER;
        for (int x = centerX - SAMPLE_RADIUS; x <= centerX + SAMPLE_RADIUS && budget > 0; x++) {
            for (int z = centerZ - SAMPLE_RADIUS; z <= centerZ + SAMPLE_RADIUS && budget > 0; z++) {
                long key = key(x, z);
                Entry known = chunks.get(key);
                if (known == null ? terrain.count >= MAX_CHUNKS_PER_FACTION : clock - known.sampledAt < RESAMPLE_TICKS) {
                    continue;
                }
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                budget--;
                byte[] pixels = sample(level, chunk, x, z);
                if (known != null && Arrays.equals(known.pixels, pixels)) {
                    known.sampledAt = clock;
                    continue;
                }
                chunks.put(key, new Entry(pixels, clock));
                if (known == null) {
                    terrain.count++;
                }
                terrain.dirty = true;
                terrain.outbox.add(new Pending(level.dimension(), key));
            }
        }
    }

    static byte[] sample(ServerLevel level, LevelChunk chunk, int chunkX, int chunkZ) {
        int minY = Levels.minY(level);
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        int[] heights = new int[PIXELS];
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                heights[lx + lz * 16] = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz);
            }
        }
        byte[] pixels = new byte[PIXELS];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int index = lx + lz * 16;
                int y = heights[index];
                if (y <= minY) {
                    continue;
                }
                BlockState state = chunk.getBlockState(pos.set(baseX + lx, y, baseZ + lz));
                if (state.isAir()) {
                    y--;
                    state = chunk.getBlockState(pos.set(baseX + lx, y, baseZ + lz));
                }
                MapColor colour = state.getMapColor(level, pos);
                MapColor.Brightness brightness;
                if (state.getFluidState().isEmpty()) {
                    int north = lz > 0 ? heights[index - 16] : heights[index];
                    brightness = heights[index] > north ? MapColor.Brightness.HIGH
                            : heights[index] < north ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                } else {
                    int depth = 0;
                    while (depth < MAX_WATER_DEPTH && y - depth > minY
                            && !chunk.getBlockState(pos.set(baseX + lx, y - depth - 1, baseZ + lz)).getFluidState().isEmpty()) {
                        depth++;
                    }
                    brightness = depth <= 2 ? MapColor.Brightness.HIGH : depth <= 4 ? MapColor.Brightness.NORMAL
                            : depth <= 7 ? MapColor.Brightness.LOW : MapColor.Brightness.LOWEST;
                }
                pixels[index] = colour.getPackedId(brightness);
            }
        }
        return pixels;
    }

    private void flush(UUID factionId, Terrain terrain) {
        List<ServerPlayer> online = onlineMembers(factionId);
        PacketFactionMapChunks batch = null;
        Pending next;
        while ((next = terrain.outbox.poll()) != null) {
            Entry entry = terrain.dims.get(next.dim).get(next.key);
            if (batch != null && (!batch.dim.equals(next.dim) || batch.chunks.size() >= PacketFactionMapChunks.MAX_CHUNKS)) {
                send(batch, online);
                batch = null;
            }
            if (batch == null) {
                batch = new PacketFactionMapChunks();
                batch.dim = next.dim;
            }
            batch.chunks.add(new PacketFactionMapChunks.Chunk((int) next.key, (int) (next.key >> 32), entry.pixels));
        }
        if (batch != null) {
            send(batch, online);
        }
    }

    private static void send(PacketFactionMapChunks packet, List<ServerPlayer> targets) {
        for (ServerPlayer player : targets) {
            WarForgeMod.NETWORK.sendTo(packet, player);
        }
    }

    private List<ServerPlayer> onlineMembers(UUID factionId) {
        Faction faction = hub.registry.getFaction(factionId);
        List<ServerPlayer> online = new ArrayList<>();
        if (faction != null) {
            for (UUID member : faction.getMemberIds()) {
                ServerPlayer player = WarForgeMod.MC_SERVER.getPlayerList().getPlayer(member);
                if (player != null) {
                    online.add(player);
                }
            }
        }
        return online;
    }

    /** Clears the client cache, then trickles the player's faction map through the sync queue. */
    public void sendAll(ServerPlayer player) {
        WarForgeMod.NETWORK.sendTo(PacketFactionMapChunks.resetPacket(), player);
        Faction faction = hub.registry.getFactionOfPlayer(player.getUUID());
        Terrain terrain = faction == null ? null : byFaction.get(faction.getUuid());
        if (terrain == null) {
            return;
        }
        for (Map.Entry<ResourceKey<Level>, Long2ObjectOpenHashMap<Entry>> dim : terrain.dims.entrySet()) {
            LongArrayList keys = new LongArrayList(dim.getValue().keySet());
            for (int from = 0; from < keys.size(); from += PacketFactionMapChunks.MAX_CHUNKS) {
                long[] slice = keys.subList(from, Math.min(keys.size(), from + PacketFactionMapChunks.MAX_CHUNKS)).toLongArray();
                SyncQueueHandler.enqueue(player, () -> sendKeys(player, terrain, dim.getKey(), slice));
            }
        }
    }

    private static void sendKeys(ServerPlayer player, Terrain terrain, ResourceKey<Level> dim, long[] keys) {
        PacketFactionMapChunks packet = new PacketFactionMapChunks();
        packet.dim = dim;
        Long2ObjectOpenHashMap<Entry> chunks = terrain.dims.get(dim);
        for (long key : keys) {
            Entry entry = chunks.get(key);
            packet.chunks.add(new PacketFactionMapChunks.Chunk((int) key, (int) (key >> 32), entry.pixels));
        }
        WarForgeMod.NETWORK.sendTo(packet, player);
    }

    void onMemberJoined(UUID playerId) {
        ServerPlayer player = WarForgeMod.MC_SERVER.getPlayerList().getPlayer(playerId);
        if (player != null) {
            sendAll(player);
        }
    }

    void onMemberLeft(UUID playerId) {
        ServerPlayer player = WarForgeMod.MC_SERVER.getPlayerList().getPlayer(playerId);
        if (player != null) {
            WarForgeMod.NETWORK.sendTo(PacketFactionMapChunks.resetPacket(), player);
        }
    }

    void onDisbanded(UUID factionId, Iterable<UUID> formerMembers) {
        if (byFaction.remove(factionId) != null) {
            removed.add(factionId);
        }
        for (UUID member : formerMembers) {
            onMemberLeft(member);
        }
    }

    private record Dump(UUID faction, Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Entry>> dims) {
    }

    /** Server-thread snapshot of what changed since the last one; {@link #write} runs on the writer thread. */
    public record Flush(List<Dump> dumps, List<UUID> removed) {
        public static final Flush EMPTY = new Flush(List.of(), List.of());

        public void write(Path root) throws IOException {
            if (dumps.isEmpty() && removed.isEmpty()) {
                return;
            }
            Path directory = root.resolve(DIRECTORY);
            Files.createDirectories(directory);
            for (UUID id : removed) {
                Files.deleteIfExists(directory.resolve(id + ".dat"));
            }
            for (Dump dump : dumps) {
                Path file = directory.resolve(dump.faction + ".dat");
                Path temp = file.resolveSibling(file.getFileName() + ".tmp");
                try (OutputStream output = Files.newOutputStream(temp)) {
                    NbtFiles.writeCompressed(toTag(dump), output);
                }
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    public Flush drainDirty() {
        List<Dump> dumps = new ArrayList<>();
        for (Map.Entry<UUID, Terrain> entry : byFaction.entrySet()) {
            Terrain terrain = entry.getValue();
            if (!terrain.dirty) {
                continue;
            }
            terrain.dirty = false;
            Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Entry>> copy = new HashMap<>();
            terrain.dims.forEach((dim, chunks) -> copy.put(dim, new Long2ObjectOpenHashMap<>(chunks)));
            dumps.add(new Dump(entry.getKey(), copy));
        }
        if (dumps.isEmpty() && removed.isEmpty()) {
            return Flush.EMPTY;
        }
        Flush flush = new Flush(dumps, new ArrayList<>(removed));
        removed.clear();
        return flush;
    }

    private static CompoundTag toTag(Dump dump) {
        ListTag list = new ListTag();
        dump.dims.forEach((dim, chunks) -> {
            int[] xs = new int[chunks.size()];
            int[] zs = new int[chunks.size()];
            int[] packed = new int[chunks.size() * INTS_PER_CHUNK];
            int i = 0;
            for (Long2ObjectOpenHashMap.Entry<Entry> entry : chunks.long2ObjectEntrySet()) {
                xs[i] = (int) entry.getLongKey();
                zs[i] = (int) (entry.getLongKey() >> 32);
                byte[] pixels = entry.getValue().pixels;
                for (int p = 0; p < INTS_PER_CHUNK; p++) {
                    int b = p * 4;
                    packed[i * INTS_PER_CHUNK + p] = (pixels[b] & 0xFF) | (pixels[b + 1] & 0xFF) << 8
                            | (pixels[b + 2] & 0xFF) << 16 | (pixels[b + 3] & 0xFF) << 24;
                }
                i++;
            }
            CompoundTag tag = new CompoundTag();
            tag.putString("dim", Keys.id(dim).toString());
            tag.putIntArray("x", xs);
            tag.putIntArray("z", zs);
            tag.putIntArray("pixels", packed);
            list.add(tag);
        });
        CompoundTag root = new CompoundTag();
        root.put("dims", list);
        return root;
    }

    /** Reads every faction file; files of factions that no longer exist are deleted. */
    public void load(Path root) throws IOException {
        byFaction.clear();
        removed.clear();
        Path directory = root.resolve(DIRECTORY);
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".dat")) {
                    continue;
                }
                UUID id = UUID.fromString(name.substring(0, name.length() - 4));
                if (hub.registry.getFaction(id) == null) {
                    Files.delete(file);
                    continue;
                }
                try (InputStream input = Files.newInputStream(file)) {
                    byFaction.put(id, fromTag(NbtFiles.readCompressed(input)));
                }
            }
        }
    }

    private Terrain fromTag(CompoundTag root) {
        Terrain terrain = new Terrain();
        for (Tag base : Nbt.getList(root, "dims", Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) base;
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, Ids.parse(Nbt.getString(tag, "dim")));
            int[] xs = Nbt.getIntArray(tag, "x");
            int[] zs = Nbt.getIntArray(tag, "z");
            int[] packed = Nbt.getIntArray(tag, "pixels");
            Long2ObjectOpenHashMap<Entry> chunks = new Long2ObjectOpenHashMap<>(xs.length);
            for (int i = 0; i < xs.length; i++) {
                byte[] pixels = new byte[PIXELS];
                for (int p = 0; p < INTS_PER_CHUNK; p++) {
                    int word = packed[i * INTS_PER_CHUNK + p];
                    pixels[p * 4] = (byte) word;
                    pixels[p * 4 + 1] = (byte) (word >> 8);
                    pixels[p * 4 + 2] = (byte) (word >> 16);
                    pixels[p * 4 + 3] = (byte) (word >> 24);
                }
                chunks.put(key(xs[i], zs[i]), new Entry(pixels, Integer.MIN_VALUE / 2));
            }
            terrain.dims.put(dim, chunks);
            terrain.count += chunks.size();
        }
        return terrain;
    }
}
