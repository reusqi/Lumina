package com.lumina.client;

import com.moulberry.flashback.keyframe.change.KeyframeChangeFreeze;
import com.moulberry.flashback.keyframe.impl.FreezeKeyframe;
import com.moulberry.flashback.state.EditorState;

public record OrbitTiming(int start, int end) {
    public interface Provider {
        boolean lumina$hasOrbit();
    }

    public static final OrbitTiming NONE = new OrbitTiming(0, 0);

    public static OrbitTiming read(EditorState state) {
        if (state == null) return NONE;
        long stamp = state.acquireRead();
        try {
            var scene = state.getCurrentScene(stamp);
            if (!scene.name.startsWith("Lumina orbit ")) return NONE;
            for (var track : scene.keyframeTracks) {
                var keys = track.keyframesByTick;
                if (!track.enabled || keys.size() != 2) continue;
                if (keys.firstEntry().getValue() instanceof FreezeKeyframe first
                        && keys.lastEntry().getValue() instanceof FreezeKeyframe last
                        && first.createChange() instanceof KeyframeChangeFreeze hold && hold.frozen()
                        && last.createChange() instanceof KeyframeChangeFreeze release && !release.frozen()) {
                    return new OrbitTiming(keys.firstKey(), keys.lastKey());
                }
            }
            return NONE;
        } finally {
            state.release(stamp);
        }
    }

    public int duration() {
        return end - start;
    }

    public int clipStart() {
        return Math.max(0, start - 40);
    }

    public int clipEnd(int sourceLength) {
        return Math.min(sourceLength + duration(), end + 40);
    }

    public int sourceTick(int tick) {
        if (tick < start || duration() == 0) return tick;
        return Math.max(start, tick - duration());
    }

    public int timelineTick(int tick) {
        return tick < start ? tick : tick + duration();
    }
}
