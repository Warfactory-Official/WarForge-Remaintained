package com.flansmod.warforge.common.network;

import com.flansmod.warforge.common.WarForgeConfig;
import com.flansmod.warforge.common.util.DimChunkPos;
import net.minecraft.entity.player.EntityPlayerMP;

/** Keeps client-supplied chunk positions near the sender. */
public final class ChunkRange {
    private ChunkRange() {
    }

    private static int range() {
        return WarForgeConfig.CLAIM_MANAGER_RADIUS + 1;
    }

    public static boolean allows(EntityPlayerMP player, DimChunkPos chunk) {
        if (player.dimension != chunk.dim) {
            return false;
        }
        // long: an int difference can overflow past the check
        return Math.abs((long) chunk.x - (player.getPosition().getX() >> 4)) <= range()
                && Math.abs((long) chunk.z - (player.getPosition().getZ() >> 4)) <= range();
    }

    public static DimChunkPos clamp(EntityPlayerMP player, DimChunkPos requested) {
        int px = (player.getPosition().getX() >> 4);
        int pz = (player.getPosition().getZ() >> 4);
        return new DimChunkPos(player.dimension,
                Math.max(px - range(), Math.min(px + range(), requested.x)),
                Math.max(pz - range(), Math.min(pz + range(), requested.z)));
    }
}
