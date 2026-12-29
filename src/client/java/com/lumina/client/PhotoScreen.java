package com.lumina.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static com.mojang.blaze3d.platform.InputConstants.*;

public final class PhotoScreen extends Screen {
    public Vec3 position;
    public float yaw, pitch, roll, fov;
    private final Set<Integer> keys = new HashSet<>();
    private final Vec3 subject;
    private final float facing;
    private final boolean hudHidden;
    private long previous;
    private int preset = 1, tab, capture;
    private float focus, light = 1, divider = .5f;
    private final PhotoGrade grade = new PhotoGrade();
    private static final String[] GROUPS = {"Color", "Tone", "Effects", "Cinema", "Art"};
    private static final PhotoGrade.Control[] CONTROLS = PhotoGrade.Control.values();
    private boolean cinematic = true;
    private boolean confirmSave, split, draggingDivider;
    private String gradeName;
    private int page, slot = 1;
    public final SceneDirector scene = new SceneDirector();
    private final PhotoLens lens = new PhotoLens();
    private final ShadowVolume volume = new ShadowVolume();

    public void uploadVolume(java.nio.ByteBuffer data, net.minecraft.client.renderer.state.level.CameraRenderState camera, Vec3 target) {
        volume.upload(data, camera, target, studio, scene);
    }

    private final LightStudio studio = new LightStudio();
    private Vec3 focusPoint;
    private boolean autofocus;
    private boolean original, hidden, collision, showKeys;
    private boolean library;
    private int rigSlot = 1;
    private long overwriteUntil;
    private String status = "";
    private long expiry;
    private static final int GOLD = 0xffffd997, WHITE = 0xfff6f3eb;
    private final PhotoPanel panel = new PhotoPanel();
    private final PhotoGrade hoverGrade = new PhotoGrade();
    private final LightStudio hoverLights = new LightStudio();

    PhotoScreen(Minecraft client) {
        super(Component.literal("Lumina Photo Mode"));
        var player = client.player;
        subject = player.getBoundingBox().getCenter().add(0, .32, 0);
        facing = player.getYRot();
        hudHidden = client.gui.hud.isHidden();
        portrait();
        applyPreset();
    }

    protected void init() {
        if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle();
        panel.release();
        panel.preview = -1;
        keys.clear();
    }

    public void removed() {
        if (minecraft.gui.hud.isHidden() != hudHidden) minecraft.gui.hud.toggle();
    }

    public boolean isPauseScreen() { return true; }

    private void portrait() {
        autofocus = false;
        yaw = facing + 155;
        pitch = 5;
        fov = 42;
        roll = 0;
        focus = 4;
        focusPoint = subject;
        position = subject.subtract(Vec3.directionFromRotation(pitch, yaw).scale(focus));
    }

    private void applyPreset() {
        if (studio.rig == 0 && !studio.custom) aimRig(0);
        light = 1;
        grade.reset(StudioLook.PRESETS.get(preset));
        gradeName = StudioLook.PRESETS.get(preset).name();
        original = false;
    }

    StudioLook.Frame frame() {
        if (original) return null;
        var colors = grade;
        var rig = studio;
        String name = gradeName;
        float gain = light;
        if (panel.preview >= 0 && tab == 2 && page == 0 && !hidden && capture == 0) {
            var candidate = StudioLook.PRESETS.get(panel.preview);
            hoverGrade.reset(candidate);
            colors = hoverGrade;
            name = candidate.name();
            gain = 1;
            if (studio.rig == 0 && !studio.custom) {
                hoverLights.reset(0, this, focusPoint == null ? atDepth(width*.5, height*.5, focus) : focusPoint, candidate);
                rig = hoverLights;
            }
        }
        Vec3 target = rig.target;
        float power = gain;
        var lamps = rig.lamps.stream().map(l -> l.relative(target, power)).toList();
        var edit = colors.style(name, lamps);
        float d = distance();
        return new StudioLook.Frame(target, d, edit, lens.radius(fov, aspect(), d),
                lens.peaking && !hidden && capture == 0, colors.effects(split && !hidden && capture == 0 ? divider : 0, cinematic));
    }

    private int axis(int positive, int negative) {
        return (keys.contains(positive) ? 1 : 0) - (keys.contains(negative) ? 1 : 0);
    }

    private void fly() {
        long now = System.nanoTime();
        double dt = Math.clamp((now - previous) / 1e9, 0, .08);
        previous = now;
        if (!minecraft.isWindowActive()) keys.clear();
        double speed = keys.contains(KEY_LSHIFT) ? .75 : 5;
        yaw += axis(KEY_RIGHT, KEY_LEFT) * dt * speed * 18;
        pitch = (float) Math.clamp(pitch + axis(KEY_DOWN, KEY_UP) * dt * speed * 18, -90f, 90f);
        var delta = Vec3.directionFromRotation(pitch, yaw).scale(axis(KEY_W, KEY_S))
                .add(Vec3.directionFromRotation(0, yaw + 90).scale(axis(KEY_D, KEY_A)))
                .add(0, axis(KEY_E, KEY_Q), 0);
        if (delta.lengthSqr() == 0) return;
        var next = position.add(delta.normalize().scale(dt * speed));
        if (!collision || !minecraft.level.getBlockState(net.minecraft.core.BlockPos.containing(next)).isSolidRender()) position = next;
    }

    private void focusSubject() {
        autofocus = false;
        var aim = subject.subtract(position);
        yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        pitch = (float) Math.toDegrees(Math.atan2(-aim.y, aim.horizontalDistance()));
        focusPoint = subject;
    }

    private float aspect() {
        return (float) width / Math.max(1, height);
    }

    private org.joml.Quaternionf rotation() {
        return new org.joml.Quaternionf().rotationYXZ((float) Math.toRadians(180-yaw),
                (float) Math.toRadians(-pitch), (float) Math.toRadians(roll));
    }

    Vec3 worldDirection(double x, double y, double z) {
        var v = rotation().transform(new org.joml.Vector3f((float)x, (float)y, (float)z));
        return new Vec3(v.x, v.y, v.z);
    }

    private double scale() {
        return height / (2 * Math.tan(Math.toRadians(fov) / 2));
    }

    private Vec3 atDepth(double x, double y, double depth) {
        return position.add(worldDirection((x-width*.5)*depth/scale(), (height*.5-y)*depth/scale(), -depth));
    }

    private float depth(Vec3 point) {
        return (float) point.subtract(position).dot(worldDirection(0, 0, -1));
    }

    private Vec3 pick(double x, double y) {
        return pick(x, y, false);
    }

    private Vec3 pick(double x, double y, boolean hide) {
        var end = atDepth(x, y, 96);
        var hit = minecraft.level.clip(new ClipContext(position, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.ANY, minecraft.player));
        var closest = hit.getLocation();
        net.minecraft.world.entity.Entity selected = null;
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (scene.hidden(entity) || entity.isInvisible() || entity.isSpectator()) continue;
            var point = entity.getBoundingBox().clip(position, closest);
            if (point.isPresent()) {
                selected = entity;
                closest = point.get();
            }
        }
        if (hide) {
            if (selected != null) scene.exclude(selected);
            status = selected == null ? "Click a visible subject" : "Hidden " + selected.getName().getString();
            expiry = System.nanoTime() + 2000000000L;
        }
        return closest;
    }

    private void manual(float distance) {
        autofocus = false;
        focusPoint = null;
        focus = Math.clamp(distance, .25f, 96);
    }

    private float distance() {
        return focusPoint == null ? focus : Math.clamp(depth(focusPoint), .25f, 96);
    }

    private void aimRig(int index) {
        studio.reset(index, this, focusPoint == null ? atDepth(width*.5, height*.5, focus) : focusPoint,
                StudioLook.PRESETS.get(preset));
        original = false;
        light = 1;
    }

    private int marker(GuiGraphicsExtractor g, double mouseX, double mouseY) {
        for (int i = 0; i < studio.lamps.size(); i++) {
            var lamp = studio.lamps.get(i);
            if (lamp.power == 0 && i != studio.selected) continue;
            var v = rotation().conjugate().transform(lamp.position.subtract(position).toVector3f());
            if (v.z >= -.05) continue;
            int x = (int) (width*.5 - v.x * scale()/v.z);
            int y = (int) (height*.5 + v.y * scale()/v.z);
            int size = i == studio.selected ? 6 : 4;
            if (g == null) {
                if (Math.hypot(x-mouseX, y-mouseY) <= 8) return i;
                continue;
            }
            g.fill(x-size-1, y-size-1, x+size+1, y+size+1, i == studio.selected ? WHITE : 0xff08080a);
            g.fill(x-size, y-size, x+size, y+size, lamp.swatch());
            g.text(font, Integer.toString(i+1), x+size+3, y-4, WHITE);
        }
        return -1;
    }

    private void dragLamp(double x, double y) {
        var lamp = studio.current();
        float z = depth(lamp.position);
        if (z < .15f || z >= distance() + 8) z = Math.max(.25f, distance() - 1);
        studio.place(atDepth(x, y, z));
        original = false;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.isLeftMouse() && panel.release()) return true;
        if (event.isLeftMouse() && draggingDivider) {
            draggingDivider = false;
            return true;
        }
        if (event.isLeftMouse() && studio.dragging) {
            studio.dragging = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (!keys.add(key)) return true;
        if (key == KEY_ESCAPE || PhotoMode.OPEN.matches(event)) onClose();
        else if (key == KEY_V) toggleCinema();
        else if (key == KEY_L) openLibrary();
        else if (key == KEY_M) {
            library = false;
            tab = 3;
            studio.atmosphere = true;
            original = false;
        }
        else if (key == KEY_N) toggleVolume();
        else if (key == KEY_R) {
            tab = 2;
            page = 4;
            confirmSave = false;
        }
        else if (key == KEY_J) showKeys = !showKeys;
        else if (key == KEY_H) hidden = !hidden;
        else if (key == KEY_X) compare();
        else if (key == KEY_B) original = !original;
        else if (key == KEY_G) scene.toggleGrid();
        else if (key == KEY_C) autofocus = !autofocus;
        else if (key == KEY_F) focusSubject();
        else if (key == KEY_RETURN) shoot();
        return true;
    }

    public boolean keyReleased(KeyEvent event) {
        keys.remove(event.key());
        return true;
    }

    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.isLeftMouse() && panel.drag(event.x())) return true;
        if (draggingDivider && event.isLeftMouse()) {
            divider = (float) Math.clamp(event.x()/width, .05, .95);
            return true;
        }
        if (studio.dragging && event.isLeftMouse() && tab == 3) {
            dragLamp(event.x(), event.y());
            return true;
        }
        if (!event.isRightMouse()) return false;
        float sensitivity = keys.contains(KEY_LSHIFT) ? .08f : .38f;
        yaw += dx * sensitivity;
        pitch = (float) Math.clamp(pitch + dy * sensitivity, -90f, 90f);
        return true;
    }

    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (studio.dragging) {
            var lamp = studio.current();
            var z = Math.clamp(depth(lamp.position) + dy * .25, .15, 96);
            studio.place(atDepth(x, y, z));
        } else fov = (float) Math.clamp(fov - dy * 2, 10f, 110f);
        return true;
    }

    public void stage(GameRenderState state) {
        if (!state.shouldRenderLevel) return;
        scene.stage(state);
        var window = state.windowRenderState;
        if (capture > 0 && scene.scale(window.width, window.height) == 2) {
            window.width *= 2;
            window.height *= 2;
        }
    }

    private void shoot() {
        if (capture == 0) capture = 5;
    }

    public void extractBackground(GuiGraphicsExtractor g) {}

    public void extractRenderState(GuiGraphicsExtractor g) {
        if (capture > 0) {
            if (--capture == 1) PhotoExport.save(minecraft, scene, message -> {
                status = message;
                expiry = System.nanoTime() + 3500000000L;
            });
            return;
        }
        fly();
        if (autofocus) focusPoint = pick(width*.5, height*.5);
        scene.draw(g, width, height, hidden);
        if (hidden) return;
        if (split && !original) {
            int x = Math.round(width * divider);
            g.fill(x, 0, x+1, height, GOLD);
            g.fill(x-4, height/2-9, x+5, height/2+9, GOLD);
            g.text(font, "Original", Math.max(3, x-53), 9, WHITE);
            g.text(font, "Edit", x+7, 9, GOLD);
        }
        if (tab == 3 && !original) marker(g, 0, 0);
        panel.begin(g, font, width, height, tab, next -> {
            confirmSave = false;
            page = 0;
            library = studio.colorPage = studio.atmosphere = false;
            tab = next;
        });
        if (tab == 0) {
            slider(g, "Field of view", 10, 110, fov, 2, v -> fov = Math.clamp(v, 10, 110));
            slider(g, "Roll", -180, 180, roll, 5, v -> roll = Math.clamp(v, -180, 180));
            panel.action(g, "F   Aim at player", this::focusSubject);
            panel.action(g, "Reset portrait", this::portrait);
            panel.action(g, "G   Grid   " + (scene.grid() ? "On" : "Off"), () -> scene.toggleGrid());
            panel.action(g, "Collision   " + (collision ? "On" : "Off"), () -> collision = !collision);
        } else if (tab == 1) {
            panel.choice(g, "Aperture", "f/" + lens.aperture(), () -> lens.step(-1), () -> lens.step(1));
            slider(g, "Lens mm", lens.focalLength(110, aspect()), lens.focalLength(10, aspect()), lens.focalLength(fov, aspect()), 5, v -> fov = lens.fieldOfView(v, aspect()));
            slider(g, "Sensor mm", 12, 70, lens.sensor, 4, v -> {
                float focal = lens.focalLength(fov, aspect());
                lens.sensor = Math.clamp(v, 12, 70);
                fov = lens.fieldOfView(focal, aspect());
            });
            slider(g, autofocus ? "Auto" : focusPoint == null ? "Manual" : "Locked", .25f, 96, distance(), .25f, this::manual);
            panel.action(g, "Peaking   " + (lens.peaking ? "On" : "Off"), () -> lens.peaking = !lens.peaking);
            panel.action(g, "Depth of field   " + (lens.enabled ? "On" : "Off"), () -> lens.enabled = !lens.enabled);
        } else if (tab == 2) {
            lookControls(g);
        } else if (tab == 3) {
            lighting(g);
        } else {
            scene.controls(g, panel, keys.contains(KEY_LSHIFT));
        }
        panel.footer(g, original, () -> original = !original, this::shoot);
        guides(g);
        if (System.nanoTime() < expiry) g.text(font, font.plainSubstrByWidth(status, width-180), 7, 7, GOLD);
    }

    private void guides(GuiGraphicsExtractor g) {
        int line = height < 225 ? 12 : 15;
        String info = String.format(Locale.ROOT, "%.0f mm   f/%.1f   %.1f m",
                lens.focalLength(fov, aspect()), lens.aperture(), distance());
        int x = width < 440 ? 6 : 14;
        if (System.nanoTime() >= expiry) {
            g.fill(x, x, x+font.width(info)+13, x+17, 0xb6121420);
            g.fill(x, x, x+2, x+17, GOLD);
            g.text(font, info, x+7, x+5, WHITE, false);
        }
        if (tab == 4 && scene.selecting() && !showKeys) {
            g.fill(x, height-x-35, x+144, height-x-17, 0xd410121d);
            g.text(font, "Click a subject to hide", x+6, height-x-30, GOLD, false);
        }
        String[] hints = {
            tab == 3 ? "Drag   Move light" : tab == 4 && scene.selecting() ? "Click   Hide subject" : "Click   Lock focus",
            tab == 3 ? "M   Volume    N   Compare" : "C   Autofocus",
            "WASD   Fly    Q/E   Height",
            "Right drag   Look around",
            "Shift   Fine adjustments",
            "X   Split     Enter   Photo",
            "R   Cinema    V   Bypass",
            "L   Saved lights"
        };
        int y = height-x-17;
        int size = 144;
        if (showKeys) {
            g.fill(x, y-line*hints.length-6, x+size, y, 0xd410121d);
            for (int i=0; i<hints.length; i++) {
                int baseline = y-(hints.length-i)*line;
                g.text(font, hints[i], x+6, baseline, i == 0 ? GOLD : WHITE, false);
            }
        }
        g.fill(x, y, x+size, y+17, 0xdf10121d);
        g.text(font, showKeys ? "J   Close" : "J   Keys", x+6, y+5, GOLD, false);
        g.text(font, "H Hide   Esc Exit", x+55, y+5, WHITE, false);
    }

    private void toggleVolume() {
        original = false;
        studio.active = !studio.active;
        status = studio.active ? "Volume and shadows on" : "Volume and shadows off";
        expiry = System.nanoTime() + 1600000000L;
    }

    private void toggleCinema() {
        original = false;
        cinematic = !cinematic;
        status = cinematic ? "Cinema enabled" : "Cinema bypassed";
        expiry = System.nanoTime() + 1600000000L;
    }

    private void filter(int step) {
        int current = Math.round(grade.get(PhotoGrade.Control.FILTER));
        grade.set(PhotoGrade.Control.FILTER, Math.floorMod(current+step, PhotoGrade.FILTER_NAMES.length));
        gradeName = "Custom";
        original = false;
        cinematic = true;
    }

    private void control(GuiGraphicsExtractor g, PhotoGrade.Control control) {
        slider(g, control.label, control.min, control.max, grade.get(control), control.step, value -> {
            if (page == 4 || page == 5) cinematic = true;
            grade.set(control, value);
            gradeName = "Custom";
            original = false;
        });
    }

    private void compare() {
        split = !split;
        original = false;
        draggingDivider = false;
    }

    private void lookControls(GuiGraphicsExtractor g) {
        if (page == 0) {
            panel.presets(g, preset, gradeName, index -> {
                preset = index;
                applyPreset();
            });
            control(g, PhotoGrade.Control.STRENGTH);
            control(g, PhotoGrade.Control.EXPOSURE);
            slider(g, "All lights", 0, 3, light, .25f, v -> light = Math.clamp(v, 0, 3));
            panel.action(g, "Color and effects   >", () -> page = 1);
            panel.action(g, "Save / load / reset   >", () -> page = 6);
        } else if (page == 6) {
            panel.choice(g, "Grade", "Slot " + slot, () -> changeSlot(-1), () -> changeSlot(1));
            panel.action(g, confirmSave ? "Confirm overwrite" : "Save grade", this::saveGrade);
            panel.action(g, "Load grade", this::loadGrade);
            panel.action(g, "Reset grade", () -> {
                grade.reset(StudioLook.PRESETS.get(preset));
                gradeName = StudioLook.PRESETS.get(preset).name();
                confirmSave = original = false;
            });
            panel.action(g, "X   Split preview", this::compare);
            panel.action(g, "<   Back to looks", () -> {
                confirmSave = false;
                page = 0;
            });
        } else {
            panel.choice(g, "Adjust", GROUPS[page-1], () -> page = page == 1 ? GROUPS.length : page-1, () -> page = page == GROUPS.length ? 1 : page+1);
            if (page == 5) {
                var name = PhotoGrade.FILTER_NAMES[Math.round(grade.get(PhotoGrade.Control.FILTER))];
                panel.choice(g, "Filter", name, () -> filter(-1), () -> filter(1));
                control(g, PhotoGrade.Control.AMOUNT);
                control(g, PhotoGrade.Control.DETAIL);
                panel.action(g, "V   Cinema   " + (cinematic ? "On" : "Off"), this::toggleCinema);
            } else {
                for (int i = 0; i < 4; i++) control(g, CONTROLS[(page-1)*4+i]);
            }
            panel.action(g, "<   Back to looks", () -> page = 0);
        }
    }

    private void changeSlot(int delta) {
        slot = 1 + Math.floorMod(slot-1+delta, 4);
        confirmSave = false;
    }

    private void saveGrade() {
        if (!confirmSave && grade.exists(slot)) {
            confirmSave = true;
            return;
        }
        status = grade.save(slot) ? "Saved grade to slot " + slot : "Could not save grade";
        expiry = System.nanoTime() + 3000000000L;
        confirmSave = false;
    }

    private void loadGrade() {
        confirmSave = false;
        if (grade.load(slot)) {
            cinematic = true;
            original = false;
            gradeName = "Slot " + slot;
            status = "Loaded grade from slot " + slot;
        } else status = "No valid grade in slot " + slot;
        expiry = System.nanoTime() + 3000000000L;
    }

    private void toggleShadows(LightStudio.Lamp lamp) {
        studio.active = true;
        studio.custom = true;
        lamp.shadows = !lamp.shadows;
    }

    private void openLibrary() {
        tab = 3;
        library = true;
        overwriteUntil = 0;
        studio.atmosphere = studio.colorPage = false;
    }

    private void rigMessage(String message) {
        status = message;
        expiry = System.nanoTime() + 3000000000L;
        overwriteUntil = 0;
    }

    private void saveRig() {
        if (RigLibrary.exists(rigSlot) && System.nanoTime() >= overwriteUntil) {
            overwriteUntil = System.nanoTime() + 3000000000L;
            return;
        }
        rigMessage(RigLibrary.save(rigSlot, studio, light) ? "Saved rig " + rigSlot : "Could not save rig");
    }

    private void loadRig() {
        Vec3 target = focusPoint == null ? atDepth(width*.5, height*.5, focus) : focusPoint;
        float gain = RigLibrary.load(rigSlot, studio, target);
        if (gain < 0) {
            rigMessage("No valid rig in slot " + rigSlot);
            return;
        }
        light = gain;
        original = false;
        rigMessage("Loaded rig " + rigSlot + " at focus");
    }

    private void changeRigSlot(int delta) {
        rigSlot = 1 + Math.floorMod(rigSlot-1+delta, 4);
        overwriteUntil = 0;
    }

    private void lighting(GuiGraphicsExtractor g) {
        if (library) {
            panel.choice(g, "Rig slot", Integer.toString(rigSlot), () -> changeRigSlot(-1), () -> changeRigSlot(1));
            panel.action(g, System.nanoTime() < overwriteUntil ? "Confirm overwrite" : "Save lights", this::saveRig);
            panel.action(g, "Load at focus", this::loadRig);
            panel.action(g, "Duet preset", () -> aimRig(6));
            panel.action(g, "N   Volume   " + (studio.active ? "On" : "Off"), this::toggleVolume);
            panel.action(g, "<   Light settings", () -> library = false);
            return;
        }
        var lamp = studio.current();
        int count = studio.lamps.size();
        panel.choice(g, "Light", (studio.selected + 1) + " / " + count,
                () -> studio.selected = Math.floorMod(studio.selected-1, count),
                () -> studio.selected = (studio.selected+1) % count);
        panel.swatch(g, lamp.swatch());
        if (studio.atmosphere) {
            panel.choice(g, "Shadows", lamp.shadows ? "On" : "Off",
                    () -> toggleShadows(lamp), () -> toggleShadows(lamp));
            slider(g, "Fog light", 0, 1, lamp.fog, .05f, v -> {
                lamp.fog = Math.clamp(v, 0, 1);
                studio.active = true;
            });
            slider(g, "Sun mist", 0, 1, studio.sun, .05f, v -> {
                studio.sun = Math.clamp(v, 0, 1);
                studio.active = true;
            });
            panel.choice(g, "Samples", Integer.toString(studio.samples),
                    () -> studio.samples = Math.max(8, studio.samples/2),
                    () -> studio.samples = Math.min(64, studio.samples*2));
            panel.action(g, "L   Saved lights  >", this::openLibrary);
        } else if (studio.colorPage) {
            slider(g, "Red", 0, 1, lamp.red, .1f, v -> lamp.red = Math.clamp(v, 0, 1));
            slider(g, "Green", 0, 1, lamp.green, .1f, v -> lamp.green = Math.clamp(v, 0, 1));
            slider(g, "Blue", 0, 1, lamp.blue, .1f, v -> lamp.blue = Math.clamp(v, 0, 1));
            slider(g, "Depth", .15f, 96, depth(lamp.position), .25f, v -> {
                float z = depth(lamp.position);
                lamp.position = lamp.position.add(worldDirection(0, 0, z-Math.clamp(v, .15f, 96)));
            });
            panel.action(g, "Volume and shadows  >", () -> studio.atmosphere = true);
        } else {
            panel.choice(g, "Rig", studio.custom ? "Custom" : LightStudio.NAMES[studio.rig], () -> aimRig(studio.rig-1), () -> aimRig(studio.rig+1));
            slider(g, "Power", 0, 6, lamp.power, .25f, v -> lamp.power = Math.clamp(v, 0, 6));
            slider(g, "Reach", 1, 24, lamp.reach, .5f, v -> lamp.reach = Math.clamp(v, 1, 24));
            panel.choice(g, "Beam", lamp.beam == 0 ? "Point" : (int)lamp.beam + " deg",
                    () -> { studio.custom = true; lamp.beam = lamp.beam <= 15 ? 0 : lamp.beam-5; },
                    () -> { studio.custom = true; lamp.beam = lamp.beam == 0 ? 15 : Math.min(150, lamp.beam+5); });
            panel.action(g, "Color and depth   >", () -> studio.colorPage = true);
        }
    }

    private void slider(GuiGraphicsExtractor g, String label, float min, float max, float value,
                        float increment, java.util.function.Consumer<Float> set) {
        float amount = keys.contains(KEY_LSHIFT) ? increment / 5 : increment;
        panel.slider(g, label, value, min, max, amount, v -> {
            if (tab == 3) studio.custom = true;
            original = false;
            set.accept(v);
        });
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (hidden || capture > 0 || !event.isLeftMouse()) return false;
        int margin = width < 440 ? 6 : 14;
        if (event.y() >= height-margin-17 && event.y() < height-margin
                && event.x() >= margin && event.x() < margin+144) {
            if (event.x() < margin+52) showKeys = !showKeys;
            else if (event.x() < margin+96) hidden = true;
            else onClose();
            return true;
        }
        if (!panel.click(event.x(), event.y())) {
            if (split && !original && Math.abs(event.x()-width*divider) <= 7) {
                draggingDivider = true;
                return true;
            }
            if (tab == 3) {
                studio.dragging = true;
                int hit = marker(null, event.x(), event.y());
                if (hit >= 0) studio.selected = hit;
                else dragLamp(event.x(), event.y());
            } else if (tab == 4 && scene.selecting()) {
                pick(event.x(), event.y(), true);
            } else {
                autofocus = false;
                focusPoint = pick(event.x(), event.y());
            }
            return true;
        }
        return true;
    }
}
