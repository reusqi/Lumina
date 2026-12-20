package com.lumina.client;

/** Flashback stores positions in 20 Hz replay ticks. Export time is relative to its start. */
public record ShotRange(int scene, int first, int last) {
    public boolean includes(int activeScene, double tick) {
        return scene == activeScene && tick >= first && tick < last + 1.0;
    }

    public boolean includesExport(int activeScene, int exportStart, double elapsedTicks) {
        return includes(activeScene, exportStart + elapsedTicks);
    }
}
