package com.lumina.client.mixin;

import com.lumina.client.LuminaClient;
import com.moulberry.flashback.Flashback;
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

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void lumina$process(CallbackInfo info) {
        var look = LuminaClient.look;
        if (look == null || (look.blur() == 0 && look.power() == 0)) return;
        var server = Flashback.getReplayServer();
        if (server == null || !look.replay().equals(server.getMetadata().replayIdentifier)) return;
        if (!LuminaClient.applies(look, server.getReplayTick())) return;
        var client = Minecraft.getInstance();
        var chain = client.getShaderManager().getPostChain(LUMINA_EFFECT, LevelTargetBundle.MAIN_TARGETS);
        if (chain != null) chain.process(client.gameRenderer.mainRenderTarget(), resourcePool);
    }
}

