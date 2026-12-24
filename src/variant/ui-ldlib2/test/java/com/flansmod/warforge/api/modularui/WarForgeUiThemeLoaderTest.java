package com.flansmod.warforge.api.modularui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WarForgeUiThemeLoaderTest {
    private static JsonObject bundled() throws IOException {
        try (InputStream in = WarForgeUiThemeLoaderTest.class.getResourceAsStream("/assets/warforge/ui_theme.json")) {
            return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    @Test
    void bundledFileSuppliesEveryColourKey() throws IOException {
        var theme = assertDoesNotThrow(() -> WarForgeUiThemeLoader.parse(bundled()));
        assertEquals(WarForgeUiThemeLoader.colourFields().size(), theme.colours().size());
        assertFalse(theme.plates());
        assertEquals(0xFF171B1F, theme.colours().get("headerFill"));
        assertEquals(0xEE20262B, theme.colours().get("sectionFill"));
    }

    @Test
    void missingKeyRejected() throws IOException {
        JsonObject json = bundled();
        json.remove("headerFill");
        assertThrows(IllegalStateException.class, () -> WarForgeUiThemeLoader.parse(json));
    }

    @Test
    void unknownKeyRejected() throws IOException {
        JsonObject json = bundled();
        json.addProperty("headrFill", "#000000");
        assertThrows(IllegalStateException.class, () -> WarForgeUiThemeLoader.parse(json));
    }

    @Test
    void unknownStyleRejected() throws IOException {
        JsonObject json = bundled();
        json.addProperty("panelStyle", "plate");
        assertThrows(IllegalStateException.class, () -> WarForgeUiThemeLoader.parse(json));
    }

    @Test
    void constantNamesMapToCamelCaseKeys() {
        assertEquals("headerFill", WarForgeUiThemeLoader.key("HEADER_FILL"));
        assertEquals("textLeaderAction", WarForgeUiThemeLoader.key("TEXT_LEADER_ACTION"));
    }

    @Test
    void hexForms() {
        assertEquals(0xFF141617, WarForgeUiThemeLoader.argb("k", "#141617"));
        assertEquals(0xEE141617, WarForgeUiThemeLoader.argb("k", "#ee141617"));
        assertThrows(IllegalStateException.class, () -> WarForgeUiThemeLoader.argb("k", "141617"));
        assertThrows(IllegalStateException.class, () -> WarForgeUiThemeLoader.argb("k", "#fff"));
    }
}
