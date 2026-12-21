package com.lumina.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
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
    private float focus, strength = 1, blur, light = 1, exposure;
    private boolean original, hidden, grid, collision;
    private String status = "";
    private long expiry;
    private static final int GOLD = 0xffffd997, WHITE = 0xfff6f3eb;
    private static final String[] TABS = {"Camera", "Look", "Scene"};
    private final ArrayList<Runnable> actions = new ArrayList<>();
    private int left, top, step;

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
        keys.clear();
    }

    public void removed() {
        if (minecraft.gui.hud.isHidden() != hudHidden) minecraft.gui.hud.toggle();
    }

    public boolean isPauseScreen() { return true; }

    private void portrait() {
        yaw = facing + 155;
        pitch = 5;
        fov = 42;
        roll = 0;
        focus = 4;
        position = subject.subtract(Vec3.directionFromRotation(pitch, yaw).scale(focus));
    }

    private void applyPreset() {
        blur = StudioLook.PRESETS.get(preset).blur();
        light = strength = 1;
        exposure = 0;
        original = false;
    }

    StudioLook.Frame frame() {
        if (original) return null;
        var s = StudioLook.PRESETS.get(preset);
        var lamps = s.lights().stream().map(l -> l.power(l.power() * light)).toList();
        var edit = new StudioLook(s.name(), strength, s.exposure() + exposure, s.temperature(), s.tint(),
                s.contrast(), s.saturation(), s.shadows(), s.highlights(), s.fade(), s.vignette(), s.split(), blur, lamps);
        return edit.active() ? new StudioLook.Frame(null, focus, edit) : null;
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
        var aim = subject.subtract(position);
        yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        pitch = (float) Math.toDegrees(Math.atan2(-aim.y, aim.horizontalDistance()));
        focus = (float) Math.max(.25, aim.length());
    }

    private void focusCenter() {
        var end = position.add(Vec3.directionFromRotation(pitch, yaw).scale(96));
        var hit = minecraft.level.clip(new ClipContext(position, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.ANY, minecraft.player));
        focus = (float) Math.max(.25, hit.getLocation().distanceTo(position));
    }

    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (!keys.add(key)) return true;
        if (key == KEY_ESCAPE || PhotoMode.OPEN.matches(event)) onClose();
        else if (key == KEY_H) hidden = !hidden;
        else if (key == KEY_B) original = !original;
        else if (key == KEY_G) grid = !grid;
        else if (key == KEY_F) focusSubject();
        else if (key == KEY_RETURN) shoot();
        return true;
    }

    public boolean keyReleased(KeyEvent event) {
        keys.remove(event.key());
        return true;
    }

    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() != 1) return false;
        float sensitivity = keys.contains(KEY_LSHIFT) ? .08f : .38f;
        yaw += dx * sensitivity;
        pitch = (float) Math.clamp(pitch + dy * sensitivity, -90f, 90f);
        return true;
    }

    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        fov = (float) Math.clamp(fov - dy * 2, 15f, 110f);
        return true;
    }

    private void shoot() {
        if (capture == 0) capture = 5;
    }

    public void extractBackground(GuiGraphicsExtractor g) {}

    public void extractRenderState(GuiGraphicsExtractor g) {
        if (capture > 0) {
            if (--capture == 1) Screenshot.grab(minecraft.gameDirectory, minecraft.gameRenderer.mainRenderTarget(),
                    message -> minecraft.execute(() -> {
                        status = message.getString();
                        expiry = System.nanoTime() + 3500000000L;
                    }));
            return;
        }
        fly();
        if (hidden) return;
        if (grid) for (int i = 1; i <= 2; i++) {
            g.fill(width*i/3, 0, width*i/3+1, height, 0x70ffffff);
            g.fill(0, height*i/3, width, height*i/3+1, 0x70ffffff);
        }
        left = width - 158;
        step = Math.clamp((height - 44) / 9, 13, 19);
        top = Math.max(2, (height - step * 9 - 21) / 2);
        int bottom = top + step * 9 + 18;
        g.fill(left-5, top-3, width-6, bottom, 0xdd10121a);
        g.fill(left-5, top-3, width-6, top-2, GOLD);
        g.text(font, "L U M I N A", left, top+2, GOLD);
        g.text(font, original ? "ORIGINAL" : "PHOTO", left+92, top+2, WHITE);
        for (int i = 0; i < 3; i++) {
            int x = left + i * 48;
            g.text(font, TABS[i], x+3, top+17, i == tab ? GOLD : WHITE);
            if (i == tab) g.fill(x, top+27, x+45, top+28, GOLD);
        }
        actions.clear();
        if (tab == 0) {
            row(g, "Field of view", fov, 2, v -> fov = Math.clamp(v, 15, 110));
            row(g, "Roll", roll, 5, v -> roll = Math.clamp(v, -180, 180));
            row(g, "Focus", focus, .25f, v -> focus = Math.clamp(v, .25f, 96));
            row(g, "Lens blur", blur, .5f, v -> blur = Math.clamp(v, 0, 8));
            button(g, "F   Aim at player", this::focusSubject);
            button(g, "Reset portrait", this::portrait);
        } else if (tab == 1) {
            row(g, StudioLook.PRESETS.get(preset).name(), "", () -> cycle(-1), () -> cycle(1));
            row(g, "Intensity", strength, .1f, v -> strength = Math.clamp(v, 0, 1));
            row(g, "Exposure", exposure, .1f, v -> exposure = Math.clamp(v, -2, 2));
            row(g, "Lights", light, .25f, v -> light = Math.clamp(v, 0, 3));
            row(g, "Lens blur", blur, .5f, v -> blur = Math.clamp(v, 0, 8));
            button(g, "Reset look", this::applyPreset);
        } else {
            button(g, "G   Grid   " + (grid ? "On" : "Off"), () -> grid = !grid);
            button(g, "Collision   " + (collision ? "On" : "Off"), () -> collision = !collision);
            button(g, "Focus center block", this::focusCenter);
            button(g, "F   Aim at player", this::focusSubject);
            button(g, "Reset portrait", this::portrait);
            button(g, "H   Hide controls", () -> hidden = true);
        }
        button(g, original ? "B   Show edit" : "B   Show original", () -> original = !original);
        button(g, "Enter   Take photo", this::shoot);
        if (left > 145) {
            g.text(font, "WASD   Fly    Q/E   Height", 7, height-43, WHITE);
            g.text(font, "Right drag   Look around", 7, height-32, WHITE);
            g.text(font, "Shift   Precision", 7, height-21, WHITE);
            g.text(font, "H   Hide    Esc   Exit", 7, height-10, GOLD);
        }
        if (System.nanoTime() < expiry) g.text(font, status, 7, 7, GOLD);
    }

    private void cycle(int direction) {
        preset = Math.floorMod(preset + direction, StudioLook.PRESETS.size());
        applyPreset();
    }

    private void button(GuiGraphicsExtractor g, String label, Runnable action) {
        row(g, label, null, action, action);
    }

    private void row(GuiGraphicsExtractor g, String label, float value, float increment, java.util.function.Consumer<Float> set) {
        float amount = keys.contains(KEY_LSHIFT) ? increment / 5 : increment;
        row(g, label, String.format(Locale.ROOT, "%.2f", value), () -> set.accept(value-amount), () -> set.accept(value+amount));
    }

    private void row(GuiGraphicsExtractor g, String label, String value, Runnable decrease, Runnable increase) {
        int y = top + 30 + step * (actions.size()/2);
        boolean hot = g.mouseX() >= left && g.mouseX() < left+144 && g.mouseY() >= y && g.mouseY() < y+step;
        boolean camera = actions.size() == 14;
        g.fill(left, y, left+144, y+step-1, hot ? 0xff624f37 : camera ? 0xff483b2a : 0xaa242630);
        y += (step-9)/2;
        g.text(font, label, left+4, y, camera ? GOLD : WHITE);
        if (value != null) {
            g.text(font, value, left+107-font.width(value), y, WHITE);
            g.text(font, "<", left+114, y, GOLD);
            g.text(font, ">", left+133, y, GOLD);
        }
        actions.add(decrease);
        actions.add(increase);
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (hidden || capture > 0 || event.button() != 0) return false;
        double x = event.x()-left, y = event.y()-top;
        if (x < 0 || x >= 144 || y < 14) return false;
        if (y < 30) tab = (int) x/48;
        else {
            int index = 2 * ((int)(y-30)/step) + (x >= 126 ? 1 : 0);
            if (index < actions.size()) actions.get(index).run();
        }
        return true;
    }
}
