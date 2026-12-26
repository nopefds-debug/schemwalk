package com.example.schemwalk;

import net.minecraft.client.gui.screen.ingame.Generic3x3ContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.screen.Generic3x3ContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

/** The game's own menu, with every click handled on your computer only. */
public class DispenserScreen extends Generic3x3ContainerScreen implements FakeMenu {
    public DispenserScreen(PlayerInventory player, Inventory contents, Text title) {
        super(new Generic3x3ContainerScreenHandler(-5, player, contents), player, title);
    }

    @Override
    protected void onMouseClick(Slot slot, int slotId, int button, SlotActionType action) {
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
