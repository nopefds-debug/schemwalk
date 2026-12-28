package com.example.schemwalk.mixin;

import com.example.schemwalk.Walker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While walking, only clicks in menus the server opened are sent to it. */
@Mixin(ClientPlayerInteractionManager.class)
public class PacketGuardMixin {
    @Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
    private void schemwalk$click(int syncId, int slotId, int button, SlotActionType action, PlayerEntity player, CallbackInfo ci) {
        if (!Walker.active) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Walker.serverMenu(mc)) {
            ci.cancel();
            return;
        }
        // a real menu: real items work, but a fake one must never act on the real item hidden under it
        var handler = player.currentScreenHandler;
        boolean fake = action == SlotActionType.SWAP && Walker.isFake(button);
        if (slotId >= 0 && slotId < handler.slots.size()) {
            Slot slot = handler.getSlot(slotId);
            fake |= slot.inventory instanceof PlayerInventory && Walker.isFake(slot.getIndex());
        }
        if (fake) {
            mc.player.sendMessage(Text.literal("That's a fake item"), true);
            ci.cancel();
        }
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
