package com.lumina.client.mixin;

import com.lumina.client.PhotoMode;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostPass;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Map;

@Mixin(PostPass.class)
public class PostPassMixin {
    @Shadow @Final private Map<String, GpuBuffer> customUniforms;

    @Inject(method = "addToFrame", at = @At("HEAD"))
    private void lumina$upload(CallbackInfo info) {
        var previous = customUniforms.get("LuminaStudio");
        var frame = PhotoMode.rendering;
        if (previous == null || frame == null) return;
        var look = frame.style();
        var camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        boolean world = frame.anchor() != null;
        Vector3f focus = world ? camera.viewRotationMatrix.transformPosition(frame.anchor().subtract(camera.pos).toVector3f())
                : new Vector3f(0, 0, -frame.distance());
        try (var stack = MemoryStack.stackPush()) {
            var data = stack.calloc(528);
            new Matrix4f(camera.projectionMatrix).invert().get(data);
            data.position(64);
            data.putFloat(focus.x).putFloat(focus.y).putFloat(focus.z).putFloat(look.blur());
            data.putFloat(look.exposure()).putFloat(look.temperature()).putFloat(look.tint()).putFloat(look.contrast());
            data.putFloat(look.saturation()).putFloat(look.shadows()).putFloat(look.highlights()).putFloat(look.fade());
            data.putFloat(look.strength()).putFloat(look.vignette()).putFloat(look.split()).putFloat(0);
            for (var lamp : look.lights()) {
                Vector3f offset = new Vector3f(lamp.x(), lamp.y(), lamp.z());
                if (world) camera.viewRotationMatrix.transformDirection(offset);
                data.putFloat(offset.x).putFloat(offset.y).putFloat(offset.z).putFloat(lamp.radius());
            }
            data.position(288);
            for (var lamp : look.lights()) {
                data.putFloat(lamp.red()).putFloat(lamp.green()).putFloat(lamp.blue()).putFloat(lamp.power());
            }
            data.position(448);
            for (var lamp : look.lights()) data.putFloat(lamp.cone());
            data.position(496);
            data.putFloat(frame.lensRadius()).putFloat(frame.distance()).putFloat(frame.peaking() ? 1 : 0)
                    .putFloat(look.lights().size());
            var effects = frame.effects();
            data.putFloat(effects.glow()).putFloat(effects.grain()).putFloat(effects.fringe())
                    .putFloat(effects.divider()).flip();
            var buffer = RenderSystem.getDevice().createBuffer(() -> "Lumina studio", GpuBuffer.USAGE_UNIFORM, data);
            customUniforms.put("LuminaStudio", buffer);
            previous.close();
        }
    }
}
