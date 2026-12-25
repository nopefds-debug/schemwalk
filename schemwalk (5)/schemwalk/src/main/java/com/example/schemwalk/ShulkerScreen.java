package com.example.schemwalk;

import net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.screen.ShulkerBoxScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** The game's own menu, with every click handled on your computer only. */
public class ShulkerScreen extends ShulkerBoxScreen implements FakeMenu {
    private final BlockPos pos;

    public ShulkerScreen(PlayerInventory player, Inventory contents, Text title, BlockPos pos) {
        super(new ShulkerBoxScreenHandler(-6, player, contents), player, title);
        this.pos = pos.toImmutable();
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
        Gadgets.lid(client.world, pos, false);
    }
}
