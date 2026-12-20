package com.lumina.client.mixin;

import com.lumina.client.LuminaClient;
import com.moulberry.flashback.editor.ui.ReplayUI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ReplayUI.class, remap = false)
public class ReplayMixin {
    @Inject(method = "drawOverlayInternal", at = @At(value = "INVOKE",
        target = "Lcom/moulberry/flashback/editor/ui/windows/VisualsWindow;render()V", shift = At.Shift.AFTER))
    private static void lumina$studio(CallbackInfo info) {
        LuminaClient.panel();
    }
}
