package com.lumina.client;

final class PhotoLens {
    private static final float[] STOPS = {1.4f, 1.8f, 2, 2.8f, 4, 5.6f, 8, 11, 16, 22, 32};
    int stop = 0;
    float sensor = 36;
    boolean enabled = true;
    boolean peaking;

    void step(int delta) {
        stop = Math.clamp(stop + delta, 0, STOPS.length - 1);
    }

    float aperture() {
        return STOPS[stop];
    }

    float focalLength(float verticalFov, float aspect) {
        return (float) (sensor / (2 * aspect * Math.tan(Math.toRadians(verticalFov) / 2)));
    }

    float fieldOfView(float focal, float aspect) {
        return Math.clamp((float) Math.toDegrees(2 * Math.atan(sensor / (2 * aspect * Math.max(1, focal)))), 10, 110);
    }

    float radius(float verticalFov, float aspect, float distance) {
        float focal = focalLength(verticalFov, aspect);
        float separation = Math.max(1, distance * 1000 - focal);
        return enabled ? focal * focal / (2 * sensor * aperture() * separation) : 0;
    }
}
