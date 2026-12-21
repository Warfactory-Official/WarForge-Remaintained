package com.flansmod.warforge.api.modularui;

import com.flansmod.warforge.Tags;
import com.flansmod.warforge.compat.Ids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;

public final class UiThemeReloadListeners {
    private UiThemeReloadListeners() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((AddClientReloadListenersEvent event) ->
                event.addListener(Ids.of(Tags.MODID, "ui_theme"), new WarForgeUiThemeLoader.Reload()));
    }
}
