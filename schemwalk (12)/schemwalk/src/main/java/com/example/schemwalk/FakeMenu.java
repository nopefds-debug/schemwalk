package com.example.schemwalk;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/** Marks a container menu that only exists on your computer, and holds its shared click handling. */
interface FakeMenu {
    static void click(MinecraftClient client, ScreenHandler handler, Slot slot, int slotId, int button, SlotActionType action) {
        if (!Walker.active || action == SlotActionType.THROW) return;
        if (slot != null) slotId = slot.id;
        if (slotId == -999 && action != SlotActionType.QUICK_CRAFT) return;
        if (action == SlotActionType.SWAP && button > 8) return;
        ItemStack[] before = Walker.snapshot(client);
        handler.onSlotClick(slotId, button, action, client.player);
        Walker.record(client, before);
    }

    static void closed(MinecraftClient client, ScreenHandler handler) {
        ItemStack cursor = handler.getCursorStack();
        while (Walker.active && !cursor.isEmpty()) {
            ItemStack one = cursor.copy();
            one.setCount(1);
            if (!Walker.give(client, one)) break;
            cursor.decrement(1);
        }
        handler.setCursorStack(ItemStack.EMPTY);
        client.player.currentScreenHandler = client.player.playerScreenHandler;
    }
}
