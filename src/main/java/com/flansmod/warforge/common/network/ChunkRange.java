package com.flansmod.warforge.common.network;

import com.flansmod.warforge.common.WarForgeConfig;
import com.flansmod.warforge.common.util.DimChunkPos;
import net.minecraft.server.level.ServerPlayer;

/** Keeps client-supplied chunk positions near the sender. */
public final class ChunkRange {
    private ChunkRange() {
    }

    private static int range() {
        return WarForgeConfig.CLAIM_MANAGER_RADIUS + 1;
    }

    public static boolean allows(ServerPlayer player, DimChunkPos chunk) {
        if (!player.level().dimension().equals(chunk.dim)) {
            return false;
        }
        // long: an int difference can overflow past the check
        return Math.abs((long) chunk.x - player.chunkPosition().x) <= range()
                && Math.abs((long) chunk.z - player.chunkPosition().z) <= range();
    }

    public static DimChunkPos clamp(ServerPlayer player, DimChunkPos requested) {
        int px = player.chunkPosition().x;
        int pz = player.chunkPosition().z;
        return new DimChunkPos(player.level().dimension(),
                Math.max(px - range(), Math.min(px + range(), requested.x)),
                Math.max(pz - range(), Math.min(pz + range(), requested.z)));
    }
}
