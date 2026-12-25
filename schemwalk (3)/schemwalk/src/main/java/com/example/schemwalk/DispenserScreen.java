package com.example.schemwalk;

import net.minecraft.client.gui.screen.ingame.Generic3x3ContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.Generic3x3ContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

/** The game's own dispenser/dropper menu, with every click handled on your computer only. */
public class DispenserScreen extends Generic3x3ContainerScreen {
    public DispenserScreen(PlayerInventory player, Inventory contents, Text title) {
        super(new Generic3x3ContainerScreenHandler(-5, player, contents), player, title);
    }

    // Vanilla would send a click packet here. This applies the click locally instead.
    @Override
    protected void onMouseClick(Slot slot, int slotId, int button, SlotActionType action) {
        if (!Walker.active || action == SlotActionType.THROW) return;
        if (slot != null) slotId = slot.id;
        if (slotId == -999 && action != SlotActionType.QUICK_CRAFT) return; // no dropping outside the menu
        if (action == SlotActionType.SWAP && button > 8) return;
        ItemStack[] before = Walker.snapshot(client);
        handler.onSlotClick(slotId, button, action, client.player);
        Walker.record(client, before);
    }

    // Vanilla would tell the server a container closed.
    @Override
    public void close() {
        client.setScreen(null);
    }

    @Override
    public void removed() {
        if (client.player == null) return;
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
