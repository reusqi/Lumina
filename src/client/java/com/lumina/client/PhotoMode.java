package com.lumina.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

public final class PhotoMode implements ClientModInitializer {
    static final boolean REPLAY = FabricLoader.getInstance().isModLoaded("flashback");
    private static final int DEFAULT_KEY = FabricLoader.getInstance().isModLoaded("iris") ? InputConstants.KEY_Y : InputConstants.KEY_K;
    static final KeyMapping OPEN = new KeyMapping("key.lumina.photo", DEFAULT_KEY, KeyMapping.Category.GAMEPLAY);
    public static StudioLook.Frame rendering;

    public void onInitializeClient() {
        KeyMappingHelper.registerKeyMapping(OPEN);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN.consumeClick()) {
                if (client.gui.screen() != null || client.player == null) continue;
                if (available(client)) client.gui.setScreen(new PhotoScreen(client));
                else client.gui.hud.setOverlayMessage(Component.literal("Lumina requires a private single-player world."), true);
            }
        });
    }

    static boolean available(Minecraft client) {
        var server = client.getSingleplayerServer();
        return server != null && !server.isPublished() && client.player != null && client.level != null
                && (!REPLAY || !ReplayBridge.active());
    }

    public static PhotoScreen current() {
        return Minecraft.getInstance().gui.screen() instanceof PhotoScreen photo ? photo : null;
    }

    public static StudioLook.Frame frame() {
        var photo = current();
        if (photo != null) return photo.frame();
        return REPLAY ? ReplayBridge.frame() : null;
    }
}
