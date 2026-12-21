package com.flansmod.warforge.api.modularui;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

public final class UiThemeReloadListeners {
    private UiThemeReloadListeners() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener(new WarForgeUiThemeLoader.Reload()));
    }
}
