package com.flansmod.warforge.common.network;

import com.flansmod.warforge.compat.Keys;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** Vanilla map-colour bytes (colour id * 4 + brightness), 16x16 per chunk, row-major by z. */
public class PacketFactionMapChunks extends PacketBase {
    public static final int MAX_CHUNKS = 64;
    public static final int PIXELS = 256;

    public record Chunk(int x, int z, byte[] pixels) {
    }

    public boolean reset;
    public ResourceKey<Level> dim = Level.OVERWORLD;
    public final List<Chunk> chunks = new ArrayList<>();

    public static PacketFactionMapChunks resetPacket() {
        PacketFactionMapChunks packet = new PacketFactionMapChunks();
        packet.reset = true;
        return packet;
    }

    @Override
    public void encodeInto(FriendlyByteBuf data) {
        data.writeBoolean(reset);
        data.writeUtf(Keys.id(dim).toString());
        data.writeInt(chunks.size());
        for (Chunk chunk : chunks) {
            data.writeInt(chunk.x);
            data.writeInt(chunk.z);
            data.writeBytes(chunk.pixels);
        }
    }

    @Override
    public void decodeInto(FriendlyByteBuf data) {
        reset = data.readBoolean();
        dim = PacketSecurity.readDimOrOverworld(data);
        int count = PacketSecurity.readCount(data, MAX_CHUNKS);
        for (int i = 0; i < count; i++) {
            int x = data.readInt();
            int z = data.readInt();
            byte[] pixels = new byte[PIXELS];
            data.readBytes(pixels);
            chunks.add(new Chunk(x, z, pixels));
        }
    }

    @Override
    public void handleServerSide(ServerPlayer player) {
    }
}
