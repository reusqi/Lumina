package com.lumina.client.mixin;

import com.lumina.client.PhotoMode;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class RendererMixin {
    @Shadow @Final private CrossFrameResourcePool resourcePool;
    @Unique private static final Identifier LUMINA_EFFECT = Identifier.fromNamespaceAndPath("lumina", "studio");

    @Inject(method = "extract", at = @At("TAIL"))
    private void lumina$stage(CallbackInfo info) {
        var photo = PhotoMode.current();
        if (photo != null) photo.stage(Minecraft.getInstance().gameRenderer.gameRenderState());
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
    private void lumina$process(CallbackInfo info) {
        var look = PhotoMode.frame();
        if (look == null) return;
        var client = Minecraft.getInstance();
        var chain = client.getShaderManager().getPostChain(LUMINA_EFFECT, LevelTargetBundle.MAIN_TARGETS);
        if (chain == null) return;
        PhotoMode.rendering = look;
        try {
            chain.process(client.gameRenderer.mainRenderTarget(), resourcePool);
        } finally {
            PhotoMode.rendering = null;
        }
    }
}
