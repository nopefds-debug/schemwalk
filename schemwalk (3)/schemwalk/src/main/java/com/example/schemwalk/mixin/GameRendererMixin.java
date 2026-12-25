package com.example.schemwalk.mixin;

import com.example.schemwalk.Walker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "updateCrosshairTarget", at = @At("TAIL"))
    private void schemwalk$outline(float tick, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (Walker.active && mc.player != null) mc.crosshairTarget = Walker.target(mc);
    }
}
