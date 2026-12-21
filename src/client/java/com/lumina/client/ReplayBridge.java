package com.lumina.client;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.screen.select_replay.SelectReplayScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class ReplayBridge {
    static boolean active() {
        return Flashback.getReplayServer() != null;
    }

    static StudioLook.Frame frame() {
        var server = Flashback.getReplayServer();
        return server == null ? null : LuminaClient.frame(server.getReplayTick());
    }

    static Screen open(Screen parent) {
        if (!active()) return new SelectReplayScreen(parent);
        return new Screen(Component.literal("Lumina")) {
            public void tick() {
                LuminaClient.showStudio();
                Minecraft.getInstance().gui.setScreen(null);
            }
        };
    }
}
