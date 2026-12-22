package com.lumina.client.mixin;

import com.lumina.client.PhotoMode;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelExtractor.class)
public abstract class EntityVisibilityMixin {
    @Inject(method = "isEntityVisible", at = @At("HEAD"), cancellable = true)
    private void lumina$hide(Entity entity, Frustum frustum, double x, double y, double z,
                             float partial, long time, CallbackInfoReturnable<Boolean> info) {
        var photo = PhotoMode.current();
        if (photo != null && photo.scene.hidden(entity)) info.setReturnValue(false);
    }
}
