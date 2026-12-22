package com.lumina.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.LinkedHashSet;

import java.util.UUID;

public final class SceneDirector {
    private static final String[] PAGES = {"Sky", "Subjects", "Frame"};
    private static final String[] WEATHER = {"World", "Clear", "Rain", "Storm"};
    private static final String[] GUIDES = {"Off", "Thirds", "Golden", "Cross"};
    private static final String[] FRAMES = {"Window", "2.39:1", "16:9", "4:3", "1:1", "4:5", "9:16"};
    private static final double[] RATIOS = {0, 2.39, 16d/9, 4d/3, 1, .8, 9d/16};
    private final LinkedHashSet<UUID> excluded = new LinkedHashSet<>();
    private int page, weather, guide, frame;
    private float hour = 17.75f, mist;
    private boolean overrideTime, player = true, mobs = true, particles = true;
    boolean highRes;

    public boolean hidden(Entity entity) {
        return (!player && entity == Minecraft.getInstance().player) || (!mobs && entity instanceof Mob)
                || excluded.contains(entity.getUUID());
    }

    boolean selecting() {
        return page == 1;
    }

    void exclude(Entity entity) {
        excluded.add(entity.getUUID());
    }

    public boolean customSky() {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension() == Level.OVERWORLD && (overrideTime || weather != 0);
    }

    public float rain(float natural) {
        return switch (weather) {
            case 1 -> 0;
            case 2 -> .62f;
            case 3 -> 1;
            default -> natural;
        };
    }

    void stage(GameRenderState state) {
        var scene = state.levelRenderState;
        if (!particles) scene.particlesRenderState.reset();
        var fog = scene.cameraRenderState.fogData;
        if (fog == null) return;
        if (mist > 0) {
            float end = 9 + 200 * (1-mist) * (1-mist);
            fog.environmentalStart = 0;
            fog.environmentalEnd = end;
            fog.skyEnd = end;
            fog.cloudEnd = end;
        }
        if (!customSky()) return;
        var sky = scene.skyRenderState;
        var light = state.lightmapRenderState;
        float rain = rain(scene.weatherRenderState.intensity);
        float angle = overrideTime ? (float) ((hour - 12) * Math.PI / 12) : sky.sunAngle;
        float altitude = (float) Math.cos(angle);
        float day = Math.clamp((altitude+.24f)*1.9f, 0, 1);
        float dusk = Math.max(0, 1-Math.abs(altitude)*3.3f) * (1-rain);
        float visibility = 1-.65f*rain;
        if (overrideTime) {
            sky.sunAngle = angle;
            sky.starAngle = angle;
            sky.moonAngle = angle+(float)Math.PI;
        }
        sky.starBrightness = (1-day) * (1-rain) * .65f;
        sky.rainBrightness = 1-rain;
        sky.sunriseAndSunsetColor = new Vector4f(1, .36f, .12f, dusk);
        sky.skyColor = new Vector3f(.025f, .035f, .12f).lerp(new Vector3f(.43f, .67f, .99f), day)
                .lerp(new Vector3f(.58f, .27f, .39f), dusk).mul(visibility);
        var haze = new Vector3f(.055f, .08f, .18f).lerp(new Vector3f(.73f, .84f, 1), day)
                .lerp(new Vector3f(1, .53f, .26f), dusk).mul(visibility);
        fog.color = new Vector4f(haze, 1);
        light.skyFactor = (.13f + .87f*day) * visibility;
        light.skyLightColor = new Vector3f(.48f, .6f, 1).lerp(new Vector3f(1, 1, 1), day)
                .lerp(new Vector3f(1, .72f, .46f), dusk);
        light.needsUpdate = true;
    }

    private static String toggle(String name, boolean enabled) {
        return name + (enabled ? "   On" : "   Off");
    }

    void controls(GuiGraphicsExtractor g, PhotoPanel panel, boolean fine) {
        panel.choice(g, "Scene", PAGES[page], () -> page = (page+2)%3, () -> page = (page+1)%3);
        if (page == 0) {
            panel.action(g, toggle("Custom sky", overrideTime), () -> overrideTime = !overrideTime);
            int minutes = Math.round(hour*60)%1440;
            panel.slider(g, "Time", hour, 0, 24, fine ? .05f : .25f, value -> {
                hour = value;
                overrideTime = true;
            }, String.format(java.util.Locale.ROOT, "%02d:%02d", minutes/60, minutes%60));
            panel.choice(g, "Weather", WEATHER[weather], () -> weather = (weather+3)%4, () -> weather = (weather+1)%4);
            panel.slider(g, "Fog", mist, 0, 1, fine ? .01f : .05f, value -> mist = value);
            panel.action(g, "Reset sky", () -> {
                overrideTime = false;
                weather = 0;
                hour = 17.75f;
                mist = 0;
            });
        } else if (page == 1) {
            panel.action(g, toggle("Player", player), () -> player = !player);
            panel.action(g, toggle("Mobs", mobs), () -> mobs = !mobs);
            panel.action(g, toggle("Particles", particles), () -> particles = !particles);
            panel.action(g, "Undo hide  (" + excluded.size() + ")", () -> {
                if (!excluded.isEmpty()) excluded.removeLast();
            });
            panel.action(g, "Show all", () -> {
                player = mobs = particles = true;
                excluded.clear();
            });
        } else {
            panel.choice(g, "Crop", FRAMES[frame], () -> frame = (frame+6)%7, () -> frame = (frame+1)%7);
            panel.choice(g, "Guide", GUIDES[guide], () -> guide = (guide+3)%4, () -> guide = (guide+1)%4);
            var window = Minecraft.getInstance().getWindow();
            if (canDouble(window.getWidth(), window.getHeight())) {
                panel.action(g, toggle("2x resolution", highRes), () -> highRes = !highRes);
            } else panel.readout(g, "2x exceeds limit");
            int factor = scale(window.getWidth(), window.getHeight());
            var size = crop(window.getWidth()*factor, window.getHeight()*factor);
            panel.readout(g, "PNG   " + size.width + " x " + size.height);
            panel.action(g, "Reset frame", () -> {
                guide = frame = 0;
                highRes = false;
            });
        }
    }

    private boolean canDouble(int w, int h) {
        return 4L*w*h <= 12000000 && Math.max(w,h) <= 4096;
    }

    int scale(int w, int h) {
        return highRes && canDouble(w,h) ? 2 : 1;
    }

    record Crop(int width, int height) {}

    Crop crop(int w, int h) {
        double ratio = RATIOS[frame];
        if (ratio == 0) return new Crop(w,h);
        return new Crop(Math.min(w, (int)Math.round(h*ratio)), Math.min(h, (int)Math.round(w/ratio)));
    }

    boolean grid() {
        return guide != 0;
    }

    void toggleGrid() {
        guide = grid() ? 0 : 1;
    }

    void draw(GuiGraphicsExtractor g, int width, int height, boolean hidden) {
        var size = crop(width,height);
        int x = (width-size.width)/2, y = (height-size.height)/2;
        if (frame != 0) {
            g.fill(0, 0, x, height, 0xe008090e);
            g.fill(x+size.width, 0, width, height, 0xe008090e);
            g.fill(0, 0, width, y, 0xe008090e);
            g.fill(0, y+size.height, width, height, 0xe008090e);
        }
        if (hidden || !grid()) return;
        double fraction = guide == 1 ? 1d/3 : guide == 2 ? .381966 : .5;
        for (int i=0; i<(guide == 3 ? 1 : 2); i++) {
            double t = i == 0 ? fraction : 1-fraction;
            int u = x + (int)Math.round(t*size.width);
            int v = y + (int)Math.round(t*size.height);
            g.fill(u, y, u+1, y+size.height, 0x80ffffff);
            g.fill(x, v, x+size.width, v+1, 0x80ffffff);
        }
    }
}
