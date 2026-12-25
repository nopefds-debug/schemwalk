package com.example.schemwalk;

import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/** Your normal inventory, with every click handled on your computer only. */
public class FakeInventoryScreen extends InventoryScreen implements FakeMenu {
    public FakeInventoryScreen(PlayerEntity player) {
        super(player);
    }

    @Override
    protected void onMouseClick(Slot slot, int slotId, int button, SlotActionType action) {
        int id = slot != null ? slot.id : slotId;
        if (id >= 0 && id <= 4) return; // no fake crafting: only the server can make the result
        FakeMenu.click(client, handler, slot, slotId, button, action);
    }

    @Override
    public void close() {
        client.setScreen(null);
    }

    @Override
    public void removed() {
        if (client.player == null) return;
        FakeMenu.closed(client, handler);
    }
}
