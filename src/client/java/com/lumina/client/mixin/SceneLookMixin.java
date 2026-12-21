package com.lumina.client.mixin;

import com.lumina.client.StudioLook;
import com.moulberry.flashback.state.EditorScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = EditorScene.class, remap = false)
public abstract class SceneLookMixin implements StudioLook.Scene {
    @Unique private volatile StudioLook.Settings lumina$look;

    public StudioLook.Settings lumina$getLook() {
        return lumina$look;
    }

    public void lumina$setLook(StudioLook.Settings settings) {
        lumina$look = settings;
    }
}
