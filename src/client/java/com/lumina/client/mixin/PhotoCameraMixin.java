package com.lumina.client.mixin;

import com.lumina.client.PhotoMode;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Camera.class)
public abstract class PhotoCameraMixin {
    @Shadow private boolean detached;
    @Shadow @Final private Quaternionf rotation;
    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void lumina$camera(CallbackInfo info) {
        var photo = PhotoMode.current();
        if (photo == null) return;
        detached = true;
        setPosition(photo.position);
        setRotation(photo.yaw, photo.pitch);
        rotation.rotateZ((float) Math.toRadians(photo.roll));
    }

    @Inject(method = "calculateFov", at = @At("HEAD"), cancellable = true)
    private void lumina$lens(CallbackInfoReturnable<Float> info) {
        var photo = PhotoMode.current();
        if (photo != null) info.setReturnValue(photo.fov);
    }
}
