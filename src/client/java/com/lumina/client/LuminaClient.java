package com.lumina.client;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.editor.ui.windows.StartExportWindow;
import com.moulberry.flashback.keyframe.Keyframe;
import com.moulberry.flashback.keyframe.impl.CameraOrbitKeyframe;
import com.moulberry.flashback.keyframe.impl.FOVKeyframe;
import com.moulberry.flashback.keyframe.impl.FreezeKeyframe;
import com.moulberry.flashback.keyframe.interpolation.InterpolationType;
import com.moulberry.flashback.state.*;
import imgui.moulberry90.ImGui;
import imgui.moulberry90.flag.ImGuiCond;
import imgui.moulberry90.type.ImBoolean;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import java.util.UUID;

public final class LuminaClient {
    private static final float[] distance = {6}, arc = {35}, duration = {6};
    private static final ImBoolean visible = new ImBoolean(true);
    private static boolean focusRequested;
    private static java.lang.ref.WeakReference<Object> session = new java.lang.ref.WeakReference<>(null);

    public static void showStudio() {
        visible.set(true);
        focusRequested = true;
    }
    private static Vec3 anchor;
    private static UUID focusedPlayer;
    private static int lockedTick;
    private static EditorScene lockedScene;
    private static final ImBoolean wholeOrbit = new ImBoolean(false);
    private static final ImBoolean pinLight = new ImBoolean(false);
    private static final ImBoolean bypass = new ImBoolean(false);
    private static StudioLook style = StudioLook.ORIGINAL;
    private static volatile boolean previewOriginal;
    public static StudioLook.Frame rendering;

    private static Vec3 target(Camera camera) {
        return camera.position().add(Vec3.directionFromRotation(camera.xRot(), camera.yRot())
                .scale(distance[0]));
    }

    private static void lock(Vec3 point, EditorScene scene, int tick) {
        focusedPlayer = null;
        anchor = point;
        lockedScene = scene;
        lockedTick = tick;
        pinLight.set(true);
    }

    private static void focusPlayer(Camera camera, EditorScene scene, int tick) {
        var client = Minecraft.getInstance();
        Vec3 forward = Vec3.directionFromRotation(camera.xRot(), camera.yRot());
        double best = Math.cos(Math.toRadians(15));
        UUID selected = null;
        Vec3 point = null;
        for (var player : client.level.players()) {
            if (player == client.player || player.isSpectator() || player.isInvisible()) continue;
            Vec3 center = player.getBoundingBox().getCenter();
            Vec3 delta = center.subtract(camera.position());
            double alignment = delta.normalize().dot(forward);
            if (alignment > best && delta.length() <= 96) {
                best = alignment;
                point = center;
                selected = player.getUUID();
            }
        }
        if (point == null) {
            ReplayUI.setInfoOverlay("Aim closer to a visible player within 96 blocks.");
            return;
        }
        distance[0] = (float) point.distanceTo(camera.position());
        lock(point, scene, tick);
        focusedPlayer = selected;
    }

    private static EditorScene currentScene(EditorState state) {
        long stamp = state.acquireRead();
        try {
            return state.getCurrentScene(stamp);
        } finally {
            state.release(stamp);
        }
    }

    public static StudioLook.Frame frame(int tick) {
        var state = EditorStateManager.getCurrent();
        if (state == null || (previewOriginal && !Flashback.isExporting())) return null;
        var scene = currentScene(state);
        var settings = ((StudioLook.Scene) scene).lumina$getLook();
        if (settings == null || !settings.style().active()) return null;
        int index = state.getSceneIndex();
        boolean full = settings.fullRange() && scene.exportStartTicks >= 0 && scene.exportEndTicks > scene.exportStartTicks;
        var range = new ShotRange(index, full ? scene.exportStartTicks : settings.tick(),
                full ? scene.exportEndTicks : settings.tick());
        if (Flashback.isExporting()) {
            var job = Flashback.EXPORT_JOB;
            if (!range.includesExport(index, job.getSettings().startTick(), job.getCurrentTickDouble())) return null;
        } else if (!range.includes(index, tick)) return null;
        return new StudioLook.Frame(settings.pinned() ? settings.point() : null, settings.distance(), settings.style());
    }
    public static void panel() {
        var server = Flashback.getReplayServer();
        if (server == null || Flashback.isExporting()) return;
        UUID id = server.getMetadata().replayIdentifier;
        if (session.get() != server) {
            session = new java.lang.ref.WeakReference<>(server);
            showStudio();
            reset();
        }
        var state = EditorStateManager.get(id);
        var scene = currentScene(state);
        if (scene != lockedScene) {
            reset();
            lockedScene = scene;
            lockedTick = server.getReplayTick();
            wholeOrbit.set(scene.exportEndTicks > scene.exportStartTicks && scene.exportStartTicks >= 0);
            for (var track : scene.keyframeTracks) {
                if (track.keyframesByTick.isEmpty()) continue;
                var key = track.keyframesByTick.firstEntry().getValue();
                if (key instanceof com.moulberry.flashback.keyframe.impl.TrackEntityKeyframe follow) {
                    distance[0] = (float) follow.viewOffset.length();
                    break;
                }
                if (key instanceof CameraOrbitKeyframe orbit) distance[0] = orbit.distance;
            }
            var saved = ((StudioLook.Scene) scene).lumina$getLook();
            if (saved != null) {
                useLook(saved.style(), saved.distance());
                anchor = saved.point();
                focusedPlayer = saved.player();
                lockedTick = saved.tick();
                wholeOrbit.set(saved.fullRange());
                pinLight.set(saved.pinned());
            }
        }
        if (!visible.get()) return;
        ImGui.setNextWindowSizeConstraints(350, 280, 900, 1200);
        ImGui.setNextWindowSize(375, 530, ImGuiCond.FirstUseEver);
        if (focusRequested) {
            ImGui.setNextWindowCollapsed(false);
            ImGui.setNextWindowFocus();
            focusRequested = false;
        }
        boolean expanded = ImGui.begin("Lumina Shot Studio", visible);
        try {
            if (expanded) controls(server, id);
            if (lockedScene == scene) updateLook(state, scene);
        } finally {
            ImGui.end();
        }
    }

    private static void controls(com.moulberry.flashback.playback.ReplayServer server, UUID id) {
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        var state = EditorStateManager.get(id);
        var scene = currentScene(state);
        int tick = server.getReplayTick();
        if (OrbitPlayback.canRepair(scene) && ImGui.button("Create fixed orbit copy")) {
            repair(state, scene, server.getMetadata().totalTicks);
            return;
        }
        var timing = OrbitTiming.read(state);
        if (timing.duration() > 0) {
            if (ImGui.button("Preview orbit")) {
                preview(timing);
                return;
            }
            ImGui.sameLine();
            if (ImGui.button("Export video...")) {
                server.replayPaused = true;
                StartExportWindow.open();
                return;
            }
            int total = server.getMetadata().totalTicks;
            int first = timing.clipStart();
            int last = timing.clipEnd(total);
            if (scene.exportStartTicks != first || scene.exportEndTicks != last) {
                if (ImGui.button("Set range with 2s before and after")) {
                    state.setExportTicks(first, last, total + timing.duration());
                }
            }
            if (scene.exportStartTicks >= 0 && scene.exportEndTicks >= scene.exportStartTicks) {
                ImGui.textDisabled(String.format(java.util.Locale.ROOT, "Export %.2fs to %.2fs",
                        scene.exportStartTicks / 20.0, scene.exportEndTicks / 20.0));
            }
            ImGui.separator();
        }
        boolean hasRange = scene.exportStartTicks >= 0 && scene.exportEndTicks > scene.exportStartTicks;
        if (hasRange) ImGui.checkbox("Use full export range", wholeOrbit);
        if (!hasRange || !wholeOrbit.get()) {
            if (ImGui.smallButton("Apply at playhead")) lockedTick = tick;
            ImGui.sameLine();
            ImGui.textDisabled("Tick " + lockedTick);
        }
        ImGui.checkbox("Preview original", bypass);
        previewOriginal = bypass.get();
        ImGui.sameLine();
        String label = StudioLook.PRESETS.contains(style) ? style.name() : "Custom";
        ImGui.textColored(1f, .76f, .42f, 1f, label);
        if (ImGui.beginTabBar("LuminaTools")) {
            if (ImGui.beginTabItem("Looks")) {
                var next = style.presets();
                if (next != style) useLook(next, distance[0]);
                ImGui.endTabItem();
            }
            if (ImGui.beginTabItem("Color")) {
                style = style.grade();
                ImGui.endTabItem();
            }
            if (ImGui.beginTabItem("Lights")) {
                if (anchor != null) ImGui.checkbox("Pin to locked point", pinLight);
                style = style.lighting(anchor != null && pinLight.get());
                ImGui.endTabItem();
            }
            if (ImGui.beginTabItem("Lens")) {
                if (ImGui.button("Focus nearest player to center")) focusPlayer(camera, scene, tick);
                ImGui.sliderFloat("Distance", distance, 0.5f, 96, "%.1f blocks");
                if (ImGui.button("Lock focus at center")) lock(target(camera), scene, tick);
                if (anchor != null && ImGui.button("Release focus")) {
                    anchor = null;
                    focusedPlayer = null;
                    pinLight.set(false);
                }
                float[] blur = {style.blur()};
                if (ImGui.sliderFloat("Lens blur", blur, 0, 8, "%.1f px")) {
                    style = style.withLights(style.lights(), blur[0]);
                }
                ImGui.endTabItem();
            }
            if (ImGui.beginTabItem("Orbit")) {
                orbitControls(server, state, camera, timing);
                ImGui.endTabItem();
            }
            ImGui.endTabBar();
        }
        if (!style.equals(StudioLook.ORIGINAL)) style = style.mix();
    }

    static void useLook(StudioLook next, float focusDistance) {
        style = next;
        distance[0] = focusDistance;
        bypass.set(false);
        previewOriginal = false;
    }

    static void updateLook(EditorState state, EditorScene scene) {
        var holder = (StudioLook.Scene) scene;
        var next = style.equals(StudioLook.ORIGINAL) ? null : new StudioLook.Settings(style, distance[0],
                anchor, focusedPlayer, lockedTick, wholeOrbit.get(), pinLight.get());
        if (java.util.Objects.equals(holder.lumina$getLook(), next)) return;
        holder.lumina$setLook(next);
        state.markDirty();
    }
    private static void orbitControls(com.moulberry.flashback.playback.ReplayServer server,
                                      EditorState state, Camera camera, OrbitTiming timing) {
        ImGui.sliderFloat("Arc", arc, -150, 150, "%.0f deg");
        ImGui.sliderFloat("Duration", duration, 1, 12, "%.1f s");
        int start = timing.sourceTick(server.getReplayTick());
        int end = start + Math.round(duration[0] * 20);
        if (!server.replayPaused) {
            ImGui.textWrapped("Pause the replay to create a shot.");
        } else if (start >= server.getMetadata().totalTicks) {
            ImGui.textWrapped("Move before the end of the replay.");
        } else if (ImGui.button("Create frozen orbit")) {
            createOrbit(state, camera, start, end);
        }
        ImGui.separator();
    }

    static void preview(OrbitTiming timing) {
        var server = Flashback.getReplayServer();
        server.goToReplayTick(timing.clipStart());
        server.replayPaused = false;
    }

    private static void reset() {
        distance[0] = 6;
        anchor = null;
        lockedScene = null;
        wholeOrbit.set(false);
        style = StudioLook.ORIGINAL;
        pinLight.set(false);
        bypass.set(false);
        previewOriginal = false;
    }

    private static void createOrbit(EditorState state, Camera camera, int start, int end) {
        boolean transfer = anchor != null && currentScene(state) == lockedScene;
        Vec3 subject = transfer ? anchor : target(camera);
        Vec3 delta = subject.subtract(camera.position());
        float range = (float) delta.length();
        if (range < 0.1f) {
            ReplayUI.setInfoOverlay("Move away from the focus point first.");
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = (float) Math.toDegrees(Math.atan2(-delta.y, delta.horizontalDistance()));
        Vector3d center = new Vector3d(subject.x, subject.y, subject.z);
        EditorScene scene = new EditorScene("Lumina orbit " + start);
        scene.exportStartTicks = start;
        scene.exportEndTicks = end;
        track(scene, start, end,
                new CameraOrbitKeyframe(center, range, yaw, pitch, InterpolationType.EASE_IN_OUT),
                new CameraOrbitKeyframe(new Vector3d(center), range, yaw + arc[0], pitch, InterpolationType.EASE_IN_OUT));
        track(scene, start, end, new FreezeKeyframe(true, 0), new FreezeKeyframe(false, 0));
        track(scene, start, end, new FOVKeyframe(camera.getFov()), new FOVKeyframe(camera.getFov()));
        UUID player = transfer ? focusedPlayer : null;
        OrbitPlayback.finish(scene, Flashback.getReplayServer().getMetadata().totalTicks, player);
        addScene(state, scene);
        lockedScene = scene;
        lockedTick = start;
        wholeOrbit.set(true);
        distance[0] = range;
        if (player != null) pinLight.set(false);
        updateLook(state, scene);
        ReplayUI.setInfoOverlay("Orbit created. Playback resumes after the spin.");
    }

    static void repair(EditorState state, EditorScene source, int total) {
        var client = Minecraft.getInstance();
        var players = client.level.players().stream()
                .filter(p -> p != client.player && !p.isSpectator()).toList();
        UUID player = lockedScene == source ? focusedPlayer : null;
        if (player == null && players.size() == 1) player = players.getFirst().getUUID();
        var scene = OrbitPlayback.fixedCopy(source, total, player);
        addScene(state, scene);
        reset();
        var server = Flashback.getReplayServer();
        server.replayPaused = true;
        server.goToReplayTick(Math.max(0, scene.exportStartTicks - 20));
        ReplayUI.setInfoOverlay("Fixed copy selected. Press Play to preview.");
    }

    private static void addScene(EditorState state, EditorScene scene) {
        long stamp = state.acquireWrite();
        try {
            var scenes = state.getScenes(stamp);
            scenes.add(scene);
            state.setSceneIndex(scenes.size() - 1, stamp);
        } finally {
            state.release(stamp);
        }
        state.markDirty();
    }

    private static void track(EditorScene scene, int start, int end, Keyframe first, Keyframe last) {
        KeyframeTrack track = new KeyframeTrack(first.keyframeType());
        track.enabled = true;
        track.keyframesByTick.put(start, first);
        track.keyframesByTick.put(end, last);
        scene.keyframeTracks.add(track);
    }
}
