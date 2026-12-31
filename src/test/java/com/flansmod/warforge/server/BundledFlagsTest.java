package com.flansmod.warforge.server;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledFlagsTest {
    private static byte[] read(String file) throws IOException {
        try (InputStream in = BundledFlagsTest.class.getResourceAsStream("/warforge_flags/" + file)) {
            assertNotNull(in, file);
            return in.readAllBytes();
        }
    }

    @Test
    void bundledFlagsMeetTheCustomFlagLimits() throws IOException {
        for (String name : new String(read("index.txt"), StandardCharsets.UTF_8).split("\\R")) {
            if (name.isBlank()) {
                continue;
            }
            byte[] png = read(name + ".png");
            ByteBuffer header = ByteBuffer.wrap(png);
            assertEquals(0x89504E470D0A1A0AL, header.getLong(0), name);
            int width = header.getInt(16);
            int height = header.getInt(20);
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            assertEquals(image.getWidth(), width, name);
            assertEquals(image.getHeight(), height, name);
            assertTrue(png.length <= ServerFlagRegistry.MAX_FILE_SIZE_BYTES, name);
            assertTrue(Math.min(width, height) >= ServerFlagRegistry.MIN_DIMENSION
                    && Math.max(width, height) <= ServerFlagRegistry.MAX_DIMENSION
                    && Math.max(width, height) <= ServerFlagRegistry.MAX_ASPECT_RATIO * Math.min(width, height), name);
        }
    }
}
