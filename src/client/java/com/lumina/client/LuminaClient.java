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
    private static final float[] blur = {0}, power = {0}, radius = {5};
    private static final float[] offsetX = {-2}, offsetY = {1}, offsetZ = {1};
    private static final float[] color = {1, 0.65f, 0.32f};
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
    public static volatile Look look;

    public record Look(UUID replay, ShotRange range, Vec3 subject, float blur, Vec3 light, float radius,
                       float power, float red, float green, float blue) {}

    private static Vec3 target(Camera camera) {
        return camera.position().add(Vec3.directionFromRotation(camera.xRot(), camera.yRot())
                .scale(distance[0]));
    }

    private static void lock(Vec3 point, EditorScene scene, int tick) {
        focusedPlayer = null;
        anchor = point;
        lockedScene = scene;
        lockedTick = tick;
        wholeOrbit.set(false);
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

    public static boolean applies(Look effect, int tick) {
        var state = EditorStateManager.getCurrent();
        if (state == null) return false;
        if (Flashback.isExporting()) {
            var job = Flashback.EXPORT_JOB;
            return effect.range().includesExport(state.getSceneIndex(),
                    job.getSettings().startTick(), job.getCurrentTickDouble());
        }
        return effect.range().includes(state.getSceneIndex(), tick) && currentScene(state) == lockedScene;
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
        if (!visible.get()) return;
        ImGui.setNextWindowSize(350, 390, ImGuiCond.FirstUseEver);
        if (focusRequested) {
            ImGui.setNextWindowCollapsed(false);
            ImGui.setNextWindowFocus();
            focusRequested = false;
        }
        boolean expanded = ImGui.begin("Lumina Shot Studio", visible);
        try {
            if (expanded) controls(server, id);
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
        if (ImGui.button("Focus nearest player to center")) focusPlayer(camera, scene, tick);
        ImGui.textDisabled("Manual focus / blocks");
        ImGui.sliderFloat("Distance", distance, 0.5f, 96, "%.1f");
        if (ImGui.button("Lock focus at center")) lock(target(camera), scene, tick);
        if (anchor != null && scene == lockedScene) {
            ImGui.sliderFloat("Lens blur", blur, 0, 5, "%.1f px");
            ImGui.separator();
            ImGui.textDisabled("Point light / world offsets");
            ImGui.sliderFloat("Power", power, 0, 3);
            ImGui.colorEdit3("Light color", color);
            ImGui.sliderFloat("Radius", radius, 0.5f, 24);
            ImGui.sliderFloat("East", offsetX, -12, 12);
            ImGui.sliderFloat("Up", offsetY, -12, 12);
            ImGui.sliderFloat("South", offsetZ, -12, 12);
            boolean hasRange = scene.exportStartTicks >= 0 && scene.exportEndTicks > scene.exportStartTicks;
            if (hasRange) ImGui.checkbox("Use full export range", wholeOrbit);
            boolean extended = hasRange && wholeOrbit.get();
            int first = extended ? scene.exportStartTicks : lockedTick;
            int last = extended ? scene.exportEndTicks : lockedTick;
            var range = new ShotRange(state.getSceneIndex(), first, last);
            look = new Look(id, range, anchor, blur[0], anchor.add(offsetX[0], offsetY[0], offsetZ[0]),
                    radius[0], power[0], color[0], color[1], color[2]);
            ImGui.textWrapped((extended ? "Ticks " + first + " to " + last : "Only tick " + first)
                    + (range.includes(state.getSceneIndex(), tick) ? " / active" : " / outside shot"));
            if (ImGui.button("Clear focus and lighting")) reset();
        }
        ImGui.separator();
        ImGui.sliderFloat("Arc", arc, -150, 150, "%.0f deg");
        ImGui.sliderFloat("Duration", duration, 1, 12, "%.1f s");
        int start = server.getReplayTick();
        int end = start + Math.round(duration[0] * 20);
        if (!server.replayPaused) {
            ImGui.textWrapped("Pause the replay to create a shot.");
        } else if (end > server.getMetadata().totalTicks) {
            ImGui.textWrapped("Move earlier or shorten the shot to fit the replay.");
        } else if (ImGui.button("Create frozen orbit")) {
            createOrbit(EditorStateManager.get(id), camera, start, end);
        }
        ImGui.separator();
    }

    static void preview(OrbitTiming timing) {
        var server = Flashback.getReplayServer();
        server.goToReplayTick(timing.clipStart());
        server.replayPaused = false;
    }

    private static void reset() {
        look = null;
        anchor = null;
        lockedScene = null;
        wholeOrbit.set(false);
        power[0] = blur[0] = 0;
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
        if (transfer) {
            lock(subject, scene, start);
            focusedPlayer = player;
            look = null;
        }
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
