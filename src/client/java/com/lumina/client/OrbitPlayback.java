package com.lumina.client;

import com.moulberry.flashback.combo_options.TrackingBodyPart;
import com.moulberry.flashback.keyframe.impl.CameraOrbitKeyframe;
import com.moulberry.flashback.keyframe.impl.FreezeKeyframe;
import com.moulberry.flashback.keyframe.impl.TrackEntityKeyframe;
import com.moulberry.flashback.keyframe.interpolation.InterpolationType;
import com.moulberry.flashback.state.EditorScene;
import com.moulberry.flashback.state.KeyframeTrack;
import org.joml.Vector3d;
import java.util.UUID;

final class OrbitPlayback {
    static boolean canRepair(EditorScene scene) {
        if (!scene.name.startsWith("Lumina orbit ") || scene.keyframeTracks.size() != 3) return false;
        var orbit = scene.keyframeTracks.getFirst().keyframesByTick;
        var freeze = scene.keyframeTracks.get(1).keyframesByTick;
        return orbit.size() == 2 && freeze.size() == 2
                && orbit.get(scene.exportStartTicks) instanceof CameraOrbitKeyframe
                && orbit.get(scene.exportEndTicks) instanceof CameraOrbitKeyframe
                && freeze.get(scene.exportEndTicks) instanceof FreezeKeyframe last
                && ((com.moulberry.flashback.keyframe.change.KeyframeChangeFreeze) last.createChange()).frozen();
    }

    static EditorScene fixedCopy(EditorScene original, int total, UUID player) {
        var copy = new EditorScene(original.name + " (fixed)");
        copy.exportStartTicks = original.exportStartTicks;
        copy.exportEndTicks = original.exportEndTicks;
        for (var track : original.keyframeTracks) {
            var clone = new KeyframeTrack(track.keyframeType);
            clone.enabled = track.enabled;
            clone.customName = track.customName;
            clone.customColour = track.customColour;
            track.keyframesByTick.forEach((tick, key) -> clone.keyframesByTick.put(tick, key.copy()));
            copy.keyframeTracks.add(clone);
        }
        finish(copy, total, player);
        return copy;
    }
    static void finish(EditorScene scene, int total, UUID player) {
        int start = scene.exportStartTicks;
        int end = scene.exportEndTicks;
        var motion = scene.keyframeTracks.getFirst();
        var freeze = scene.keyframeTracks.get(1);
        freeze.keyframesByTick.put(end, new FreezeKeyframe(false, 0));
        var timing = new OrbitTiming(start, end);
        scene.exportStartTicks = timing.clipStart();
        scene.exportEndTicks = timing.clipEnd(total);
        if (player == null) return;

        var first = follow(player, (CameraOrbitKeyframe) motion.keyframesByTick.get(start));
        var last = follow(player, (CameraOrbitKeyframe) motion.keyframesByTick.get(end));
        var tracking = new KeyframeTrack(first.keyframeType());
        tracking.enabled = true;
        tracking.keyframesByTick.put(0, first.copy());
        tracking.keyframesByTick.put(start, first);
        tracking.keyframesByTick.put(end, last);
        tracking.keyframesByTick.put(total + end - start, last.copy());
        scene.keyframeTracks.set(0, tracking);
    }

    private static TrackEntityKeyframe follow(UUID player, CameraOrbitKeyframe camera) {
        return new TrackEntityKeyframe(player, TrackingBodyPart.ROOT, camera.yaw, camera.pitch,
                new Vector3d(0, 0.9, 0), new Vector3d(0, 0, camera.distance), 0,
                InterpolationType.EASE_IN_OUT);
    }
}
