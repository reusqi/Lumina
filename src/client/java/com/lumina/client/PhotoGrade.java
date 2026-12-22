package com.lumina.client;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class PhotoGrade {
    enum Control {
        TEMPERATURE("Temperature", -1, 1, .1f),
        TINT("Tint", -1, 1, .1f),
        SATURATION("Saturation", 0, 2, .1f),
        CONTRAST("Contrast", .5f, 1.65f, .05f),
        SHADOWS("Shadows", -.6f, .6f, .05f),
        HIGHLIGHTS("Highlights", -.7f, .7f, .05f),
        FADE("Fade", 0, .25f, .025f),
        SPLIT("Split tone", -1, 1, .1f),
        VIGNETTE("Vignette", 0, .85f, .05f),
        GLOW("Glow", 0, 1, .1f),
        GRAIN("Film grain", 0, 1, .1f),
        FRINGE("Fringe", 0, 1, .1f),
        EXPOSURE("Exposure", -2, 2, .1f),
        STRENGTH("Intensity", 0, 1, .1f);

        final String label;
        final float min, max, step;

        Control(String label, float min, float max, float step) {
            this.label = label;
            this.min = min;
            this.max = max;
            this.step = step;
        }
    }

    private static final Gson JSON = new Gson();
    private static final Path DIRECTORY = FabricLoader.getInstance().getConfigDir().resolve("lumina");
    private final EnumMap<Control, Float> values = new EnumMap<>(Control.class);
    private record Saved(int version, Map<Control, Float> settings) {}

    void reset(StudioLook s) {
        values.put(Control.TEMPERATURE, s.temperature());
        values.put(Control.TINT, s.tint());
        values.put(Control.SATURATION, s.saturation());
        values.put(Control.CONTRAST, s.contrast());
        values.put(Control.SHADOWS, s.shadows());
        values.put(Control.HIGHLIGHTS, s.highlights());
        values.put(Control.FADE, s.fade());
        values.put(Control.SPLIT, s.split());
        values.put(Control.VIGNETTE, s.vignette());
        values.put(Control.GLOW, 0f);
        values.put(Control.GRAIN, 0f);
        values.put(Control.FRINGE, 0f);
        values.put(Control.EXPOSURE, s.exposure());
        values.put(Control.STRENGTH, s.strength());
    }

    float get(Control control) {
        return values.get(control);
    }

    void set(Control control, float value) {
        values.put(control, Math.clamp(value, control.min, control.max));
    }

    StudioLook style(String name, List<StudioLook.Light> lights) {
        return new StudioLook(name, get(Control.STRENGTH), get(Control.EXPOSURE), get(Control.TEMPERATURE),
                get(Control.TINT), get(Control.CONTRAST), get(Control.SATURATION), get(Control.SHADOWS),
                get(Control.HIGHLIGHTS), get(Control.FADE), get(Control.VIGNETTE), get(Control.SPLIT), 0, lights);
    }

    StudioLook.Effects effects(float divider) {
        return new StudioLook.Effects(get(Control.GLOW), get(Control.GRAIN), get(Control.FRINGE), divider);
    }

    private Path file(int slot) {
        return DIRECTORY.resolve("photo-grade-" + slot + ".json");
    }

    boolean exists(int slot) {
        return Files.isRegularFile(file(slot));
    }

    boolean save(int slot) {
        try {
            Files.createDirectories(DIRECTORY);
            Path temp = Files.createTempFile(DIRECTORY, "grade-", ".tmp");
            try {
                Files.writeString(temp, JSON.toJson(new Saved(1, values)));
                Files.move(temp, file(slot), StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    boolean load(int slot) {
        try {
            var saved = JSON.fromJson(Files.readString(file(slot)), Saved.class);
            if (saved == null || saved.version != 1 || saved.settings == null) return false;
            for (var control : Control.values()) {
                var value = saved.settings.get(control);
                if (value == null || !Float.isFinite(value) || value < control.min || value > control.max) return false;
            }
            values.putAll(saved.settings);
            return true;
        } catch (IOException | RuntimeException ex) {
            return false;
        }
    }
}
