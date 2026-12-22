package com.lumina.client.mixin;

import com.lumina.client.PhotoMode;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class SkyLightMixin {
    @Shadow private boolean needsUpdate;
    @Unique private boolean lumina$changed;

    @Inject(method = "extract", at = @At("HEAD"))
    private void lumina$refresh(CallbackInfo info) {
        var photo = PhotoMode.current();
        boolean changed = photo != null && photo.scene.customSky();
        if (changed || lumina$changed) needsUpdate = true;
        lumina$changed = changed;
    }
}
