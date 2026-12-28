package com.example.schemwalk.mixin;

import com.example.schemwalk.Walker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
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

    /** The normal walking view and hand bob, driven by the pretend body. */
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void schemwalk$bob(MatrixStack matrices, float tick, CallbackInfo ci) {
        if (!Walker.active) return;
        float g = -Walker.distance(tick) * MathHelper.PI;
        float h = Walker.stride(tick);
        matrices.translate(MathHelper.sin(g) * h * 0.5f, -Math.abs(MathHelper.cos(g) * h), 0f);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(g) * h * 3f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(Math.abs(MathHelper.cos(g - 0.2f) * h) * 5f));
        ci.cancel();
    }

    /** Screen tilt when you take fake fall damage. */
    @Inject(method = "tiltViewWhenHurt", at = @At("TAIL"))
    private void schemwalk$tilt(MatrixStack matrices, float tick, CallbackInfo ci) {
        float left = Walker.hurt - tick;
        if (!Walker.active || left <= 0) return;
        float f = left / 10f;
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-MathHelper.sin(f * f * f * f * MathHelper.PI) * 14f));
    }
}
