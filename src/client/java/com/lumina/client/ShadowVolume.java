package com.lumina.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;

final class ShadowVolume {
    private static final int EDGE = 48;
    private static final int BOX_LIMIT = 16;
    private final int[] blocks = new int[EDGE * EDGE * EDGE / Integer.SIZE];
    private final byte[] detail = new byte[1000];
    private BlockPos origin;

    private byte occupancy(net.minecraft.world.phys.shapes.VoxelShape shape) {
        int mask = 0;
        for (var box : shape.toAabbs()) {
            for (int i = 0; i < 8; i++) {
                if (box.contains(.25 + .5*(i&1), .25 + .5*((i>>1)&1), .25 + .5*(i>>2))) mask |= 1 << i;
            }
        }
        return (byte) mask;
    }

    private void rebuild(BlockPos corner) {
        var level = Minecraft.getInstance().level;
        var pos = new BlockPos.MutableBlockPos();
        java.util.Arrays.fill(blocks, 0);
        java.util.Arrays.fill(detail, (byte)0);
        for (int z = 0; z < EDGE; z++) {
            for (int y = 0; y < EDGE; y++) {
                for (int x = 0; x < EDGE; x++) {
                    pos.set(corner.getX()+x, corner.getY()+y, corner.getZ()+z);
                    var state = level.getBlockState(pos);
                    if (!state.isSolidRender()) {
                        if (x < 19 || x >= 29 || y < 19 || y >= 29 || z < 19 || z >= 29 || !state.canOcclude()) continue;
                        byte mask = occupancy(state.getOcclusionShape());
                        if (mask == 0) continue;
                        detail[x-19 + 10*(y-19 + 10*(z-19))] = mask;
                    }
                    int index = x + EDGE * (y + EDGE * z);
                    blocks[index >>> 5] |= 1 << (index & 31);
                }
            }
        }
        origin = corner;
    }

    void upload(ByteBuffer data, CameraRenderState camera, Vec3 target, LightStudio studio, SceneDirector scene) {
        if (!studio.active) return;
        int mask = 0;
        for (int i = 0; i < studio.lamps.size(); i++) {
            var lamp = studio.lamps.get(i);
            if (lamp.shadows) mask |= 1 << i;
            data.putFloat(656 + 4*i, lamp.fog);
        }
        if (mask == 0 && studio.sun == 0 && studio.lamps.stream().noneMatch(l -> l.fog > 0)) return;
        var center = BlockPos.containing(target);
        if (origin == null || !origin.offset(24,24,24).closerThan(center, 2)) rebuild(center.offset(-24,-24,-24));
        var corner = Vec3.atLowerCornerOf(origin);
        new Matrix4f(camera.viewRotationMatrix).transpose().get(576, data);
        var eye = camera.pos.subtract(corner);
        data.position(640);
        data.putFloat((float)eye.x).putFloat((float)eye.y).putFloat((float)eye.z).putFloat(mask);
        float angle = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.skyRenderState.sunAngle;
        data.putFloat(696, -(float)Math.sin(angle));
        data.putFloat(700, (float)Math.cos(angle));
        data.position(720);
        var mc = Minecraft.getInstance();
        int count = 0;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity) || scene.hidden(entity) || entity.isInvisible()) continue;
            var bounds = entity.getBoundingBox();
            var mid = bounds.getCenter().subtract(corner);
            if (mid.distanceToSqr(new Vec3(24,24,24)) > 576) continue;
            double h = bounds.getYsize();
            if (entity == mc.player && h > 1.3) {
                if (count > BOX_LIMIT-3) continue;
                box(data, mid.add(0,h*.36,0), .26,.25,.26);
                box(data, mid.add(0,h*.04,0), .32,h*.18,.23);
                box(data, mid.add(0,-h*.32,0), .23,h*.18,.19);
                count += 3;
            } else {
                box(data, mid, bounds.getXsize()*.48,h*.49,bounds.getZsize()*.48);
                count++;
            }
            if (count == BOX_LIMIT) break;
        }
        data.position(704);
        data.putFloat(count).putFloat(studio.samples).putFloat(studio.sun).putFloat(1);
        data.position(1232);
        data.asIntBuffer().put(blocks);
        data.position(15056);
        data.put(detail);
    }

    private static void box(ByteBuffer data, Vec3 p, double x, double y, double z) {
        data.putFloat((float)p.x).putFloat((float)p.y).putFloat((float)p.z).putFloat(0);
        data.putFloat((float)x).putFloat((float)y).putFloat((float)z).putFloat(0);
    }
}
