package com.lumina.client.mixin;

import com.lumina.client.LuminaClient;
import com.moulberry.flashback.editor.ui.windows.VisualsWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = VisualsWindow.class, remap = false)
public class VisualsMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lcom/moulberry/flashback/editor/ui/ImGuiHelper;separatorWithText(Ljava/lang/String;)V"))
    private static void lumina$panel(CallbackInfo info) {
        if (imgui.moulberry90.ImGui.button("Open Lumina Shot Studio")) LuminaClient.showStudio();
    }
}
