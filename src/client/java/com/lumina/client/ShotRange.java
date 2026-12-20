package com.lumina.client;

public record ShotRange(int scene, int first, int last) {
    public boolean includes(int activeScene, double tick) {
        return scene == activeScene && tick >= first && tick < last + 1.0;
    }

    public boolean includesExport(int activeScene, int exportStart, double elapsedTicks) {
        return includes(activeScene, exportStart + elapsedTicks);
    }
}
