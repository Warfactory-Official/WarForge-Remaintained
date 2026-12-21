package com.flansmod.warforge.api.modularui;

import com.flansmod.warforge.Tags;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.flansmod.warforge.compat.Ids;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// TODO: bus = Bus.MOD deprecated for removal in NeoForge 21.1; confirm replacement for the 26.x nodes.
@EventBusSubscriber(modid = Tags.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class WarForgeUiThemeLoader {
    static final String FILE = "ui_theme.json";

    private WarForgeUiThemeLoader() {
    }

    @SubscribeEvent
    static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new Reload());
    }

    static List<Field> colourFields() {
        return Arrays.stream(WarForgeUiTheme.class.getFields())
                .filter(f -> Modifier.isStatic(f.getModifiers()) && !Modifier.isFinal(f.getModifiers())
                        && f.getType() == int.class)
                .toList();
    }

    static String key(String constant) {
        StringBuilder key = new StringBuilder();
        for (String part : constant.split("_")) {
            String lower = part.toLowerCase(Locale.ROOT);
            key.append(key.isEmpty() ? lower : Character.toUpperCase(lower.charAt(0)) + lower.substring(1));
        }
        return key.toString();
    }

    static Map<String, Integer> parse(JsonObject json) {
        Map<String, Integer> colours = new LinkedHashMap<>();
        for (Field field : colourFields()) {
            String key = key(field.getName());
            if (!json.has(key)) {
                throw new IllegalStateException(FILE + ": missing " + key);
            }
            colours.put(key, argb(key, json.get(key).getAsString()));
        }
        for (String key : json.keySet()) {
            if (!colours.containsKey(key)) {
                throw new IllegalStateException(FILE + ": unknown " + key);
            }
        }
        return colours;
    }

    static int argb(String key, String hex) {
        if (!hex.startsWith("#") || (hex.length() != 7 && hex.length() != 9)) {
            throw new IllegalStateException(FILE + ": " + key + " = " + hex + " is not #RRGGBB or #AARRGGBB");
        }
        long value = Long.parseLong(hex.substring(1), 16);
        return (int) (hex.length() == 7 ? 0xFF000000L | value : value);
    }

    static void apply(Map<String, Integer> colours) {
        try {
            for (Field field : colourFields()) {
                field.setInt(null, colours.get(key(field.getName())));
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class Reload extends SimplePreparableReloadListener<Map<String, Integer>> {
        @Override
        protected Map<String, Integer> prepare(ResourceManager manager, ProfilerFiller profiler) {
            Resource resource = manager.getResource(Ids.of(Tags.MODID, FILE))
                    .orElseThrow(() -> new IllegalStateException("missing " + FILE));
            try (Reader reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                return parse(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        protected void apply(Map<String, Integer> colours, ResourceManager manager, ProfilerFiller profiler) {
            WarForgeUiThemeLoader.apply(colours);
        }
    }
}
