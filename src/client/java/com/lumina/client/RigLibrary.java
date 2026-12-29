package com.lumina.client;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

final class RigLibrary {
    private static final Gson JSON = new Gson();
    private static final Path DIRECTORY = FabricLoader.getInstance().getConfigDir().resolve("lumina");

    private record LampData(StudioLook.Light light, float fog, boolean shadows) {
        boolean valid() {
            return light != null && between(light.x(), -512, 512) && between(light.y(), -512, 512)
                    && between(light.z(), -512, 512) && between(light.radius(), 1, 24)
                    && between(light.red(), 0, 1) && between(light.green(), 0, 1) && between(light.blue(), 0, 1)
                    && between(light.power(), 0, 6) && between(light.cone(), 0, 150) && between(fog, 0, 1);
        }
    }

    private record Rig(int version, List<LampData> lights, int samples, float sun, float gain, boolean active) {
        boolean valid() {
            return version == 1 && lights != null && lights.size() == LightStudio.LIMIT
                    && lights.stream().allMatch(l -> l != null && l.valid())
                    && (samples == 8 || samples == 16 || samples == 32 || samples == 64)
                    && between(sun, 0, 1) && between(gain, 0, 3);
        }
    }

    private static boolean between(float value, float min, float max) {
        return value >= min && value <= max;
    }

    private static Path file(int slot) {
        return DIRECTORY.resolve("rig-" + slot + ".json");
    }

    static boolean exists(int slot) {
        return Files.isRegularFile(file(slot));
    }

    static boolean save(int slot, LightStudio studio, float gain) {
        var lamps = studio.lamps.stream().map(l -> new LampData(l.relative(studio.target, 1), l.fog, l.shadows)).toList();
        var rig = new Rig(1, lamps, studio.samples, studio.sun, gain, studio.active);
        if (!rig.valid()) return false;
        try {
            Files.createDirectories(DIRECTORY);
            Path temp = Files.createTempFile(DIRECTORY, "rig-", ".tmp");
            try {
                Files.writeString(temp, JSON.toJson(rig));
                Files.move(temp, file(slot), StandardCopyOption.REPLACE_EXISTING);
                return true;
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException ex) {
            return false;
        }
    }

    static float load(int slot, LightStudio studio, Vec3 target) {
        try {
            var rig = JSON.fromJson(Files.readString(file(slot)), Rig.class);
            if (rig == null || !rig.valid()) return -1;
            var lamps = new ArrayList<LightStudio.Lamp>();
            for (var saved : rig.lights) {
                var l = saved.light;
                var lamp = new LightStudio.Lamp(target.add(l.x(), l.y(), l.z()), l);
                lamp.fog = saved.fog;
                lamp.shadows = saved.shadows;
                lamps.add(lamp);
            }
            studio.lamps.clear();
            studio.lamps.addAll(lamps);
            studio.samples = rig.samples;
            studio.sun = rig.sun;
            studio.active = rig.active;
            studio.target = target;
            studio.selected = studio.rig = 0;
            studio.dragging = false;
            studio.custom = true;
            return rig.gain;
        } catch (IOException | RuntimeException ex) {
            return -1;
        }
    }
}
