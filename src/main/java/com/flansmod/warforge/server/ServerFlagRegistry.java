package com.flansmod.warforge.server;

import com.flansmod.warforge.common.util.Globs;
import java.util.Set;
import java.util.Locale;
import java.util.HashSet;
import com.flansmod.warforge.common.WarForgeConfig;
import com.flansmod.warforge.common.WarForgeMod;
import com.flansmod.warforge.common.network.PacketFlagChunk;
import com.flansmod.warforge.common.network.PacketFlagManifest;
import com.flansmod.warforge.common.network.SyncQueueHandler;
import net.minecraft.server.level.ServerPlayer;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ServerFlagRegistry {
    public static final int MAX_FILE_SIZE_BYTES = 2 * 1024 * 1024;
    public static final int MAX_DIMENSION = 512;
    public static final int MIN_DIMENSION = 8;
    public static final double MAX_ASPECT_RATIO = 2.0;
    private static final int CHUNK_SIZE = 30_000;
    private static final String BUNDLED_DIR = "/warforge_flags/";

    private final ExecutorService syncExecutor = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "WarForge-FlagSync");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<String, CustomFlagData> customFlags = new HashMap<String, CustomFlagData>();

    public void reload() {
        flagWhitelist = parseFlagWhitelist(WarForgeConfig.FLAG_WHITELIST);
        customFlags.clear();
        loadBundledFlags();
        Path dir = getCustomFlagsDir();
        try {
            Files.createDirectories(dir);
            try (var files = Files.list(dir)) {
                files.filter(Files::isRegularFile)
                        .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                        .forEach(this::tryLoadCustomFlag);
            }
        } catch (IOException e) {
            WarForgeMod.LOGGER.error("Failed to reload custom flags", e);
        }
    }

    private static volatile Map<String, Set<UUID>> flagWhitelist = Map.of();

    private void loadBundledFlags() {
        try (InputStream index = ServerFlagRegistry.class.getResourceAsStream(BUNDLED_DIR + "index.txt")) {
            if (index == null) {
                throw new IOException("missing " + BUNDLED_DIR + "index.txt");
            }
            for (String name : new String(index.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (name.isBlank()) {
                    continue;
                }
                try (InputStream in = ServerFlagRegistry.class.getResourceAsStream(BUNDLED_DIR + name + ".png")) {
                    if (in == null) {
                        throw new IOException("missing " + name + ".png");
                    }
                    if (isCustomFlagAvailable(name)) {
                        byte[] png = in.readAllBytes();
                        ByteBuffer header = ByteBuffer.wrap(png);
                        customFlags.put(name, new CustomFlagData(name, header.getInt(16), header.getInt(20), png));
                    }
                }
            }
        } catch (IOException e) {
            WarForgeMod.LOGGER.error("Failed to load bundled flags", e);
        }
    }

    private static boolean isCustomFlagAvailable(String id) {
        for (String allowed : WarForgeConfig.CUSTOM_FLAG_ALLOWLIST) {
            if (allowed != null && !allowed.isBlank()
                    && Globs.matches(allowed.trim().toLowerCase(Locale.ROOT), id.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** Parses the {@code flagId=uuid1,uuid2} entries; a listed flag is exclusive to those players. */
    private static Map<String, Set<UUID>> parseFlagWhitelist(String[] entries) {
        HashMap<String, Set<UUID>> parsed = new HashMap<>();
        for (String entry : entries) {
            int eq = entry == null ? -1 : entry.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String flagId = entry.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            if (flagId.isEmpty()) {
                continue;
            }
            Set<UUID> uuids = parsed.computeIfAbsent(flagId, k -> new HashSet<>());
            for (String raw : entry.substring(eq + 1).split(",")) {
                String trimmed = raw.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    uuids.add(UUID.fromString(trimmed));
                } catch (IllegalArgumentException e) {
                    WarForgeMod.LOGGER.warn("Ignoring invalid UUID '{}' in flag whitelist entry for {}", trimmed, flagId);
                }
            }
        }
        return Map.copyOf(parsed);
    }

    private static boolean isFlagAllowedForPlayer(String flagId, UUID player) {
        Set<UUID> allowed = flagWhitelist.get(flagId.trim().toLowerCase(Locale.ROOT));
        return allowed == null || (player != null && allowed.contains(player));
    }

    public boolean isAvailable(String flagId) {
        if (flagId == null || flagId.isEmpty()) {
            return false;
        }
        if (flagId.startsWith("custom:")) {
            return customFlags.containsKey(flagId.substring("custom:".length()));
        }
        return false;
    }

    public boolean isAvailable(String flagId, UUID player) {
        return isAvailable(flagId) && isFlagAllowedForPlayer(flagId, player);
    }

    public List<String> getAvailableFlagIds() {
        ArrayList<String> result = new ArrayList<String>();
        ArrayList<String> customIds = new ArrayList<String>(customFlags.keySet());
        Collections.sort(customIds);
        for (String id : customIds) {
            result.add("custom:" + id);
        }
        return result;
    }

    public List<String> getAvailableFlagIds(UUID player) {
        ArrayList<String> result = new ArrayList<String>();
        for (String id : getAvailableFlagIds()) {
            if (isFlagAllowedForPlayer(id, player)) {
                result.add(id);
            }
        }
        return result;
    }

    public void syncToPlayer(ServerPlayer player) {
        PacketFlagManifest manifest = new PacketFlagManifest();
        manifest.flagIds.addAll(getAvailableFlagIds(player.getUUID()));
        WarForgeMod.NETWORK.sendTo(manifest, player);

        for (CustomFlagData data : customFlags.values()) {
            syncExecutor.submit(() -> prepareCustomFlagPackets(player, data));
        }
    }

    private void prepareCustomFlagPackets(ServerPlayer player, CustomFlagData data) {
        int totalChunks = Math.max(1, (int) Math.ceil(data.bytes.length / (double) CHUNK_SIZE));
        for (int index = 0; index < totalChunks; index++) {
            final int start = index * CHUNK_SIZE;
            final int end = Math.min(data.bytes.length, start + CHUNK_SIZE);
            final byte[] chunk = new byte[end - start];
            System.arraycopy(data.bytes, start, chunk, 0, chunk.length);
            final PacketFlagChunk packet = new PacketFlagChunk();
            packet.flagId = "custom:" + data.id;
            packet.width = data.width;
            packet.height = data.height;
            packet.partIndex = index;
            packet.totalParts = totalChunks;
            packet.data = chunk;
            // SyncQueueHandler is main-thread only
            WarForgeMod.MC_SERVER.execute(() -> SyncQueueHandler.enqueue(player, () -> {
                if (WarForgeMod.MC_SERVER.getPlayerList().getPlayer(player.getUUID()) != null) {
                    WarForgeMod.NETWORK.sendTo(packet, player);
                }
            }));
        }
    }

    private void tryLoadCustomFlag(Path file) {
        String fileName = file.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0) {
            return;
        }
        try {
            long size = Files.size(file);
            if (size <= 0 || size > MAX_FILE_SIZE_BYTES) {
                WarForgeMod.LOGGER.warn("Skipping custom flag {} due to file size {}", fileName, size);
                return;
            }
            tryLoadCustomFlag(fileName.substring(0, dot), Files.readAllBytes(file));
        } catch (IOException e) {
            WarForgeMod.LOGGER.error("Failed to load custom flag {}", fileName, e);
        }
    }

    private void tryLoadCustomFlag(String id, byte[] raw) {
        if (!isCustomFlagAvailable(id)) {
            return;
        }
        try {
            if (raw.length == 0 || raw.length > MAX_FILE_SIZE_BYTES) {
                WarForgeMod.LOGGER.warn("Skipping custom flag {} due to file size {}", id, raw.length);
                return;
            }

            int[] dimensions = readImageDimensions(raw);
            if (dimensions == null) {
                WarForgeMod.LOGGER.warn("Skipping custom flag {} because it is not a readable image", id);
                return;
            }
            if (!validateDimensions(id, dimensions[0], dimensions[1])) {
                return;
            }

            BufferedImage source = ImageIO.read(new ByteArrayInputStream(raw));
            if (source == null) {
                WarForgeMod.LOGGER.warn("Skipping custom flag {} because it could not be decoded", id);
                return;
            }
            if (!validateDimensions(id, source.getWidth(), source.getHeight())) {
                return;
            }

            byte[] sanitized = sanitize(source);
            if (sanitized.length > MAX_FILE_SIZE_BYTES) {
                WarForgeMod.LOGGER.warn("Skipping custom flag {} because the sanitized image is too large ({} bytes)", id, sanitized.length);
                return;
            }

            customFlags.put(id, new CustomFlagData(id, source.getWidth(), source.getHeight(), sanitized));
        } catch (IOException e) {
            WarForgeMod.LOGGER.error("Failed to load custom flag {}", id, e);
        }
    }

    private boolean validateDimensions(String fileName, int width, int height) {
        if (width > MAX_DIMENSION || height > MAX_DIMENSION) {
            WarForgeMod.LOGGER.warn("Skipping custom flag {} because dimensions {}x{} exceed {}x{}", fileName, width, height, MAX_DIMENSION, MAX_DIMENSION);
            return false;
        }
        if (width < MIN_DIMENSION || height < MIN_DIMENSION) {
            WarForgeMod.LOGGER.warn("Skipping custom flag {} because dimensions {}x{} are below the minimum of {}x{}", fileName, width, height, MIN_DIMENSION, MIN_DIMENSION);
            return false;
        }
        double ratio = (double) Math.max(width, height) / Math.min(width, height);
        if (ratio > MAX_ASPECT_RATIO) {
            WarForgeMod.LOGGER.warn("Skipping custom flag {} because aspect ratio {}:{} exceeds {}:1", fileName, width, height, MAX_ASPECT_RATIO);
            return false;
        }
        return true;
    }

    private static int[] readImageDimensions(byte[] raw) throws IOException {
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(raw))) {
            if (stream == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                return new int[]{reader.getWidth(0), reader.getHeight(0)};
            } finally {
                reader.dispose();
            }
        }
    }

    private static byte[] sanitize(BufferedImage source) throws IOException {
        BufferedImage clean = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = clean.createGraphics();
        try {
            graphics.drawImage(source, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(clean, "PNG", out);
        return out.toByteArray();
    }

    public static Path getCustomFlagsDir() {
        return Paths.get("resources", "warforge", "flags");
    }

    private static final class CustomFlagData {
        private final String id;
        private final int width;
        private final int height;
        private final byte[] bytes;

        private CustomFlagData(String id, int width, int height, byte[] bytes) {
            this.id = id;
            this.width = width;
            this.height = height;
            this.bytes = bytes;
        }
    }
}
