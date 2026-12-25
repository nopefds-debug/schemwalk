package com.example.schemwalk.mixin;

import com.example.schemwalk.FakeInventoryScreen;
import com.example.schemwalk.Walker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While walking, no click, pick, drop or swap reaches the real player or the server. */
@Mixin(MinecraftClient.class)
public abstract class ClientMixin {
    @Shadow @Final public GameOptions options;

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void schemwalk$attack(CallbackInfoReturnable<Boolean> cir) {
        if (Walker.active) cir.setReturnValue(false);
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void schemwalk$breaking(boolean breaking, CallbackInfo ci) {
        if (Walker.active) ci.cancel();
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void schemwalk$use(CallbackInfo ci) {
        if (Walker.active) ci.cancel();
    }

    @Inject(method = "doItemPick", at = @At("HEAD"), cancellable = true)
    private void schemwalk$pick(CallbackInfo ci) {
        if (Walker.active) ci.cancel();
    }

    @Inject(method = "handleInputEvents", at = @At("HEAD"))
    private void schemwalk$drops(CallbackInfo ci) {
        if (!Walker.active) return;
        while (options.dropKey.wasPressed()) {}
        while (options.swapHandsKey.wasPressed()) {}
        while (options.inventoryKey.wasPressed()) {
            MinecraftClient mc = (MinecraftClient) (Object) this;
            mc.setScreen(new FakeInventoryScreen(mc.player));
        }
    }
}
