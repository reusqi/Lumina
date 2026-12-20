package com.lumina.client.mixin;

import com.lumina.client.OrbitTiming;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.state.EditorState;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ReplayServer.class, remap = false)
public abstract class ReplayClockMixin implements OrbitTiming.Provider {
    @Shadow private int currentTick;
    @Shadow private volatile int targetTick;

    @Override
    public boolean lumina$hasOrbit() {
        return lumina$timing.duration() > 0;
    }

    @ModifyExpressionValue(method = "runUpdates", at = @At(value = "FIELD",
            target = "Lcom/moulberry/flashback/playback/ReplayServer;isFrozen:Z",
            opcode = Opcodes.GETFIELD, ordinal = 2))
    private boolean lumina$allowSeekDuringHold(boolean frozen) {
        return frozen && (!lumina$hasOrbit() || currentTick == lumina$timing.sourceTick(targetTick));
    }

    @Shadow public abstract EditorState getEditorState();
    @Unique private volatile OrbitTiming lumina$timing = OrbitTiming.NONE;
    @Unique private static final String TARGET = "Lcom/moulberry/flashback/playback/ReplayServer;targetTick:I";
    @Unique private static final String TOTAL = "Lcom/moulberry/flashback/playback/ReplayServer;totalTicks:I";

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void lumina$readTimeline(CallbackInfo info) {
        lumina$timing = OrbitTiming.read(getEditorState());
    }

    @ModifyExpressionValue(method = {"getTotalReplayTicks", "handleActions", "tickServer"},
            at = @At(value = "FIELD", target = TOTAL, opcode = Opcodes.GETFIELD))
    private int lumina$extendTimeline(int total) {
        return total + lumina$timing.duration();
    }

    @ModifyExpressionValue(method = "tickServer", at = @At(value = "FIELD",
            target = "Lcom/moulberry/flashback/playback/ReplayServer;currentTick:I", opcode = Opcodes.GETFIELD))
    private int lumina$compareTimelineTicks(int current) {
        return lumina$timing.timelineTick(current);
    }

    @ModifyExpressionValue(method = "handleActions",
            slice = @Slice(from = @At(value = "FIELD", target = TARGET, opcode = Opcodes.PUTFIELD, ordinal = 0)),
            at = @At(value = "FIELD", target = TARGET, opcode = Opcodes.GETFIELD))
    private int lumina$readRecording(int target) {
        return lumina$timing.sourceTick(target);
    }

    @ModifyExpressionValue(method = "runUpdates", at = @At(value = "FIELD", target = TARGET,
            opcode = Opcodes.GETFIELD, ordinal = 1))
    private int lumina$detectSourceChange(int target) {
        return lumina$timing.sourceTick(target);
    }
}

