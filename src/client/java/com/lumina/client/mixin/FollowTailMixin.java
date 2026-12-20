package com.lumina.client.mixin;

import com.lumina.client.OrbitTiming;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.keyframe.Keyframe;
import com.moulberry.flashback.keyframe.impl.TrackEntityKeyframe;
import com.moulberry.flashback.state.KeyframeTrack;
import java.util.TreeMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = KeyframeTrack.class, remap = false)
public abstract class FollowTailMixin {
    @Shadow public TreeMap<Integer, Keyframe> keyframesByTick;

    @ModifyVariable(method = "createKeyframeChange", at = @At("HEAD"), argsOnly = true)
    private float lumina$continueLegacyFollow(float tick) {
        if (keyframesByTick.isEmpty() || tick <= keyframesByTick.lastKey()) return tick;
        if (!(keyframesByTick.lastEntry().getValue() instanceof TrackEntityKeyframe)) return tick;
        var server = Flashback.getReplayServer();
        if (server == null || !((OrbitTiming.Provider) server).lumina$hasOrbit()) return tick;
        int originalEnd = server.getMetadata().totalTicks;
        return keyframesByTick.lastKey() == originalEnd ? originalEnd : tick;
    }
}
