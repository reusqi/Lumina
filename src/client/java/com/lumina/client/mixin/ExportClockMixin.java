package com.lumina.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.lumina.client.OrbitTiming;
import com.moulberry.flashback.exporting.ExportJob;
import com.moulberry.flashback.exporting.ExportSettings;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ExportJob.class, remap = false)
public abstract class ExportClockMixin {
    @Shadow @Final private ExportSettings settings;
    @Shadow private double currentTickDouble;
    @Unique private OrbitTiming lumina$orbit = OrbitTiming.NONE;

    @Inject(method = "doExport", at = @At("HEAD"))
    private void lumina$readOrbit(CallbackInfo info) {
        lumina$orbit = OrbitTiming.read(settings.editorState());
    }

    @ModifyExpressionValue(method = "doExport", at = @At(value = "FIELD",
            target = "Lcom/moulberry/flashback/exporting/ExportJob$TickInfo;clientTick:D"))
    private double lumina$advanceRecordedTime(double clientTick) {
        if (lumina$orbit.duration() == 0) return clientTick;
        int holdStart = Math.max(0, lumina$orbit.start() - settings.startTick());
        int release = lumina$orbit.end() - settings.startTick();
        if (release <= 0 || currentTickDouble < holdStart) return clientTick;
        if (currentTickDouble <= release) return holdStart;
        return currentTickDouble - (release - holdStart);
    }
}
