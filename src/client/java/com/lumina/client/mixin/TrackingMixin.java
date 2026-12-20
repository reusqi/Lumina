package com.lumina.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.lumina.client.OrbitTiming;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.keyframe.change.KeyframeChangeTrackEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = KeyframeChangeTrackEntity.class, remap = false)
public abstract class TrackingMixin {
    @WrapOperation(method = "apply", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/DeltaTracker$Timer;getGameTimeDeltaPartialTick(Z)F"))
    private float lumina$matchRenderedPlayer(DeltaTracker.Timer timer, boolean ignoreFreeze,
                                              Operation<Float> original, @Local Entity subject) {
        var server = Flashback.getReplayServer();
        boolean frozen = server != null && ((OrbitTiming.Provider) server).lumina$hasOrbit()
                && subject.level().tickRateManager().isEntityFrozen(subject);
        return original.call(timer, ignoreFreeze && !frozen);
    }
}

