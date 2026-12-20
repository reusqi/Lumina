package com.lumina.client.mixin;

import com.lumina.client.LuminaClient;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostPass;
import org.joml.Matrix4f;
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
        var look = LuminaClient.look;
        if (previous == null || look == null) return;
        var camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        var light = look.light().subtract(camera.pos);
        var subject = look.subject().subtract(camera.pos);
        float focus = -camera.viewRotationMatrix.transformPosition(subject.toVector3f()).z;
        Matrix4f inverse = new Matrix4f(camera.projectionMatrix).mul(camera.viewRotationMatrix).invert();
        try (var stack = MemoryStack.stackPush()) {
            // Four matrix columns followed by three std140 vec4 values.
            var data = stack.malloc(112);
            inverse.get(data);
            data.position(64);
            data.putFloat((float) light.x).putFloat((float) light.y).putFloat((float) light.z).putFloat(look.radius());
            data.putFloat(look.red()).putFloat(look.green()).putFloat(look.blue()).putFloat(look.power());
            data.putFloat(Math.max(0.05f, focus)).putFloat(look.blur()).putLong(0).flip();
            var buffer = RenderSystem.getDevice().createBuffer(() -> "Lumina studio", GpuBuffer.USAGE_UNIFORM, data);
            customUniforms.put("LuminaStudio", buffer);
            previous.close();
        }
    }
}
