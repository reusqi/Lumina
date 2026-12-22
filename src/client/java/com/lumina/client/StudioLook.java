package com.lumina.client;

import com.google.gson.Gson;
import com.moulberry.flashback.editor.ui.ReplayUI;
import imgui.moulberry90.ImGui;
import imgui.moulberry90.type.ImInt;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

public record StudioLook(String name, float strength, float exposure, float temperature, float tint,
                         float contrast, float saturation, float shadows, float highlights,
                         float fade, float vignette, float split, float blur, List<Light> lights) {
    private static final Gson JSON = new Gson();
    private static final Path LIBRARY = FabricLoader.getInstance().getConfigDir().resolve("lumina");
    private static final String[] SLOTS = {"Custom 1", "Custom 2", "Custom 3", "Custom 4"};
    private static final String[] ROLES = {"Key", "Fill", "Rim"};
    private static final class Editor {
        static final ImInt slot = new ImInt();
        static final ImInt selectedLight = new ImInt();
    }


    public record Light(float x, float y, float z, float radius, float red, float green, float blue,
                        float power, float cone) {
        Light power(float value) {
            return new Light(x, y, z, radius, red, green, blue, value, cone);
        }
    }

    public interface Scene {
        Settings lumina$getLook();
        void lumina$setLook(Settings settings);
    }

    public record Settings(StudioLook style, float distance, Vec3 point, UUID player, int tick,
                           boolean fullRange, boolean pinned) {}

    public record Effects(float glow, float grain, float fringe, float divider,
                          float bokeh, float softness, float rays, float diffusion,
                          int filter, float amount, float detail) {
        public Effects(float glow, float grain, float fringe, float divider) {
            this(glow, grain, fringe, divider, 0, 0, 0, 0, 0, 0, 0);
        }
    }

    public record Frame(Vec3 anchor, float distance, StudioLook style, float lensRadius, boolean peaking, Effects effects) {
        public Frame(Vec3 anchor, float distance, StudioLook style) {
            this(anchor, distance, style, -1, false, new Effects(0, 0, 0, 0));
        }
    }

    private static final List<Light> OFF = List.of(
            new Light(-2, 1.5f, 2, 6, 1, .72f, .4f, 0, 0),
            new Light(2, .5f, 1.5f, 5, .35f, .7f, 1, 0, 0),
            new Light(1.5f, 2, -1, 5, 1, .48f, .16f, 0, 0));

    static final StudioLook ORIGINAL = new StudioLook("Original", 1, 0, 0, 0, 1, 1, 0, 0, 0, 0, 0, 0, OFF);
    static final StudioLook SUNSET = new StudioLook("Amber Coast", 1, -.12f, .48f, .09f, 1.16f, 1.13f,
            .08f, -.19f, .035f, .35f, .78f, 2.5f, rig(1.55f, .72f, 1.2f));
    static final List<StudioLook> PRESETS = List.of(ORIGINAL, SUNSET,
            new StudioLook("Blue Hour", 1, -.52f, -.55f, .18f, 1.14f, .92f, .03f, -.12f, .04f, .38f, .35f, 2, rig(1.8f, .85f, 1.6f)),
            new StudioLook("Evergreen", 1, -.08f, -.12f, -.24f, 1.1f, 1.22f, .09f, -.28f, .025f, .24f, .33f, 1.5f, rig(.9f, .4f, .6f)),
            new StudioLook("Soft Film", 1, .32f, .24f, .14f, .98f, .83f, .07f, -.38f, .085f, .15f, .15f, 2, OFF),
            new StudioLook("Silver Screen", 1, 0, 0, 0, 1.36f, 0, .06f, -.15f, .03f, .44f, 0, 2, rig(1.4f, .4f, 1)));

    private static List<Light> rig(float key, float fill, float rim) {
        return List.of(OFF.get(0).power(key), OFF.get(1).power(fill), OFF.get(2).power(rim));
    }

    boolean active() {
        return strength > 0 && !equals(ORIGINAL);
    }

    private static float slider(String label, float value, float min, float max) {
        float[] edit = {value};
        ImGui.sliderFloat(label, edit, min, max, "%.2f");
        return Math.clamp(edit[0], min, max);
    }

    StudioLook presets() {
        StudioLook next = this;
        for (var preset : PRESETS) {
            if (ImGui.selectable(preset.name, equals(preset))) next = preset;
        }
        ImGui.separator();
        ImGui.combo("Slot", Editor.slot, SLOTS);
        Path file = LIBRARY.resolve("look-" + Editor.slot.get() + ".json");
        if (ImGui.button("Save to slot")) {
            if (save(file)) ReplayUI.setInfoOverlay("Saved " + SLOTS[Editor.slot.get()]);
        }
        ImGui.sameLine();
        if (ImGui.button("Load slot")) next = load(file, next);
        return next;
    }

    boolean save(Path path) {
        try {
            Files.createDirectories(path.getParent());
            Path temporary = Files.createTempFile(path.getParent(), "look-", ".tmp");
            try {
                Files.writeString(temporary, JSON.toJson(this));
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temporary);
            }
            return true;
        } catch (IOException ex) {
            ReplayUI.setInfoOverlay("Could not save look: " + ex.getMessage());
            return false;
        }
    }

    static StudioLook load(Path path, StudioLook fallback) {
        try {
            var saved = JSON.fromJson(Files.readString(path), StudioLook.class);
            if (saved != null && saved.name != null && saved.lights != null && saved.lights.size() == 3
                    && saved.lights.stream().allMatch(light -> light != null && light.radius > 0)) return saved;
        } catch (IOException | RuntimeException ex) {
            ReplayUI.setInfoOverlay("Could not load slot: " + ex.getMessage());
            return fallback;
        }
        ReplayUI.setInfoOverlay("No valid look in this slot");
        return fallback;
    }

    StudioLook grade() {
        if (ImGui.button("Reset grade")) return ORIGINAL.withLights(lights, blur);
        return new StudioLook(name, strength,
                slider("Exposure", exposure, -2, 2), slider("Temperature", temperature, -1, 1),
                slider("Tint", tint, -1, 1), slider("Contrast", contrast, .5f, 1.65f),
                slider("Saturation", saturation, 0, 2), slider("Shadows", shadows, -.6f, .6f),
                slider("Highlights", highlights, -.7f, .7f), slider("Fade", fade, 0, .25f),
                slider("Vignette", vignette, 0, .85f), slider("Split tone", split, -1, 1), blur, lights);
    }

    StudioLook mix() {
        return new StudioLook(name, slider("Intensity", strength, 0, 1), exposure, temperature, tint,
                contrast, saturation, shadows, highlights, fade, vignette, split, blur, lights);
    }

    StudioLook withLights(List<Light> lamps, float lens) {
        return new StudioLook(name, strength, exposure, temperature, tint, contrast, saturation, shadows,
                highlights, fade, vignette, split, lens, lamps);
    }

    StudioLook lighting(boolean world) {
        ImGui.combo("Light", Editor.selectedLight, ROLES);
        int index = Editor.selectedLight.get();
        Light lamp = lights.get(index);
        if (ImGui.button("Reset light")) lamp = OFF.get(index);
        ImGui.sameLine();
        if (ImGui.button("All off")) return withLights(OFF, blur);
        float power = slider("Power", lamp.power, 0, 4);
        float[] rgb = {lamp.red, lamp.green, lamp.blue};
        ImGui.colorEdit3("Color", rgb);
        float radius = slider("Reach", lamp.radius, 1, 18);
        boolean spot = lamp.cone > 0;
        if (ImGui.checkbox("Spotlight", spot)) spot = !spot;
        float cone = spot ? slider("Beam angle", lamp.cone > 0 ? lamp.cone : 50, 12, 120) : 0;
        ImGui.separator();
        ImGui.textDisabled(world ? "Offset from locked point" : "Offset from focus in camera view");
        float x = slider(world ? "East" : "Right", lamp.x, -10, 10);
        float y = slider("Up", lamp.y, -10, 10);
        float z = slider(world ? "South" : "Toward lens", lamp.z, -10, 10);
        var edited = new java.util.ArrayList<>(lights);
        edited.set(index, new Light(x, y, z, radius, rgb[0], rgb[1], rgb[2], power, cone));
        return withLights(List.copyOf(edited), blur);
    }
}
