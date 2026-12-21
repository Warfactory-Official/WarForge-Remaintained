package com.flansmod.warforge.common.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WFNetworkCodecTest {
    /**
     * Default instance round trip; catches width mismatches (writeVarInt vs readInt) on counts.
     * Default instance unencodable (required field null, registries absent) => skipped; needs its own round trip.
     */
    @Test
    void everyPacketDecodesExactlyWhatItEncodes() {
        List<String> failures = new ArrayList<>();
        int checked = 0;
        for (WFNetwork.Entry<?> entry : WFNetwork.PACKETS) {
            String name = entry.type().getSimpleName();
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                entry.factory().get().encodeInto(buf);
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            checked++;
            int written = buf.readableBytes();
            try {
                entry.factory().get().decodeInto(buf);
                if (buf.readableBytes() != 0) {
                    failures.add(name + ": " + buf.readableBytes() + " of " + written + " bytes unread");
                }
            } catch (RuntimeException | LinkageError e) {
                failures.add(name + ": " + e);
            }
        }
        assertTrue(checked > WFNetwork.PACKETS.size() / 2, "only " + checked + " packets encodable");
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    @Test
    void factionMapChunksRoundTrip() {
        try {
            Class.forName(Level.class.getName());
        } catch (ClassNotFoundException | LinkageError e) {
            Assumptions.abort("Level not initializable without Bootstrap: " + e);
        }
        PacketFactionMapChunks out = new PacketFactionMapChunks();
        byte[] pixels = new byte[PacketFactionMapChunks.PIXELS];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (byte) (i * 7);
        }
        out.chunks.add(new PacketFactionMapChunks.Chunk(-3, 12, pixels));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        out.encodeInto(buf);
        PacketFactionMapChunks in = new PacketFactionMapChunks();
        in.decodeInto(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(1, in.chunks.size());
        assertEquals(-3, in.chunks.get(0).x());
        assertEquals(12, in.chunks.get(0).z());
        org.junit.jupiter.api.Assertions.assertArrayEquals(pixels, in.chunks.get(0).pixels());
    }

    @Test
    void claimMapDeltaRoundTrip() {
        // 1.20.1 Forge / 26.x: Level.<clinit> needs Bootstrap (FML loader absent) => ResourceKey<Level> unobtainable here.
        try {
            Class.forName(Level.class.getName());
        } catch (ClassNotFoundException | LinkageError e) {
            Assumptions.abort("Level not initializable without Bootstrap: " + e);
        }
        PacketClaimMapDelta out = new PacketClaimMapDelta();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        out.sets.add(new PacketClaimMapDelta.Set(Level.OVERWORLD, 1, 2, a, 0x112233));
        out.sets.add(new PacketClaimMapDelta.Set(Level.OVERWORLD, 3, 4, b, 0x445566));
        out.sets.add(new PacketClaimMapDelta.Set(Level.OVERWORLD, 5, 6, a, 0x112233));
        out.removes.add(new PacketClaimMapDelta.Remove(Level.OVERWORLD, 7, 8));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        out.encodeInto(buf);
        PacketClaimMapDelta in = new PacketClaimMapDelta();
        in.decodeInto(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(out.sets, in.sets);
        assertEquals(out.removes, in.removes);
    }

    @Test
    void claimCacheStateRoundTrip() {
        try {
            Class.forName(Level.class.getName());
        } catch (ClassNotFoundException | LinkageError e) {
            Assumptions.abort("Level not initializable without Bootstrap: " + e);
        }
        PacketClaimCacheState out = new PacketClaimCacheState();
        out.first = true;
        out.dim = Level.NETHER;
        out.entries.add(new PacketClaimCacheState.Entry(1, -2, UUID.randomUUID(), 0x112233, UUID.randomUUID(), 0x445566, ClaimChunkInfo.OUTLINE_CONQUERED));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        out.encodeInto(buf);
        PacketClaimCacheState in = new PacketClaimCacheState();
        in.decodeInto(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(out.first, in.first);
        assertEquals(out.dim, in.dim);
        assertEquals(out.entries, in.entries);
        assertEquals(List.of(in), PacketClaimCacheState.decoded());
        PacketClaimCacheState.clearDecoded();
    }
}
