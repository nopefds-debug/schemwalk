package com.example.schemwalk.mixin;

import com.example.schemwalk.Settings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Headless and the thin leg, applied to your own character only. */
@Mixin(PlayerEntityModel.class)
public class PlayerModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void schemwalk$cosmetics(PlayerEntityRenderState state, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean me = mc.player != null && state.id == mc.player.getId();
        BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
        model.head.visible = !(me && Settings.headless()); // other players share this model, so always set it
        if (me && Settings.korblox()) {
            model.rightLeg.xScale = 0.35f;
            model.rightLeg.zScale = 0.35f;
        }
    }
}
