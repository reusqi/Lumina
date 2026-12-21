package com.lumina.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class LuminaModMenu implements ModMenuApi {
    public ConfigScreenFactory<Screen> getModConfigScreenFactory() {
        return parent -> {
            var client = Minecraft.getInstance();
            if (PhotoMode.available(client)) return new PhotoScreen(client);
            if (PhotoMode.REPLAY && (client.level == null || ReplayBridge.active())) return ReplayBridge.open(parent);
            return new ConfirmScreen(ok -> client.gui.setScreen(parent), Component.literal("Lumina"),
                    Component.literal("Open a private single-player world and press "
                            + PhotoMode.OPEN.getTranslatedKeyMessage().getString() + " to enter Photo Mode."),
                    Component.literal("OK"), Component.literal("Back"));
        };
    }
}
