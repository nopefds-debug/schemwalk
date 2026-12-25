package com.example.schemwalk.mixin;

import com.example.schemwalk.Walker;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Safety net: no inventory click or recipe book request reaches the server while walking. */
@Mixin(ClientPlayerInteractionManager.class)
public class PacketGuardMixin {
    @Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
    private void schemwalk$click(CallbackInfo ci) {
        if (Walker.active) ci.cancel();
    }

    @Inject(method = "clickCreativeStack", at = @At("HEAD"), cancellable = true)
    private void schemwalk$creative(CallbackInfo ci) {
        if (Walker.active) ci.cancel();
    }

    @Inject(method = "dropCreativeStack", at = @At("HEAD"), cancellable = true)
    private void schemwalk$creativeDrop(CallbackInfo ci) {
        if (Walker.active) ci.cancel();
    }

    @Inject(method = "clickRecipe", at = @At("HEAD"), cancellable = true)
    private void schemwalk$recipe(CallbackInfo ci) {
        if (Walker.active) ci.cancel();
    }
}
