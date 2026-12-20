package com.lumina.client;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.screen.select_replay.SelectReplayScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

public final class LuminaModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<Screen> getModConfigScreenFactory() {
        return LuminaModMenu::open;
    }

    private static Screen open(Screen parent) {
        var client = Minecraft.getInstance();
        if (Flashback.getReplayServer() != null) {
            return new Screen(Component.literal("Lumina")) {
                @Override
                public void tick() {
                    LuminaClient.showStudio();
                    client.gui.setScreen(null);
                }
            };
        }
        if (client.level == null) return new SelectReplayScreen(parent);
        boolean recording = Flashback.RECORDER != null;
        String message = recording
                ? "Finish your Flashback recording first. Then open Lumina again to choose a replay."
                : "Lumina edits saved Flashback replays. Leave this world to choose a recording?";
        return new ConfirmScreen(accepted -> {
            if (!accepted || recording || Flashback.RECORDER != null) {
                client.gui.setScreen(parent);
                return;
            }
            client.disconnectFromWorld(Component.translatable("menu.disconnect"));
            client.gui.setScreen(new SelectReplayScreen(new TitleScreen()));
        }, Component.literal("Lumina Shot Studio"), Component.literal(message),
           Component.literal(recording ? "OK" : "Leave and open replays"), Component.literal("Back"));
    }
}
