package com.example.schemwalk;

import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** The normal chest menu, with every click handled on your computer only. */
public class EnderScreen extends GenericContainerScreen implements FakeMenu {
    private final BlockPos pos;

    public EnderScreen(PlayerInventory player, Inventory contents, Text title, BlockPos pos) {
        super(handler(player, contents), player, title);
        this.pos = pos;
    }

    private static GenericContainerScreenHandler handler(PlayerInventory player, Inventory contents) {
        int rows = Math.max(1, Math.min(6, contents.size() / 9));
        ScreenHandlerType<GenericContainerScreenHandler> type = switch (rows) {
            case 1 -> ScreenHandlerType.GENERIC_9X1;
            case 2 -> ScreenHandlerType.GENERIC_9X2;
            case 3 -> ScreenHandlerType.GENERIC_9X3;
            case 4 -> ScreenHandlerType.GENERIC_9X4;
            case 5 -> ScreenHandlerType.GENERIC_9X5;
            default -> ScreenHandlerType.GENERIC_9X6;
        };
        return new GenericContainerScreenHandler(type, -7, player, contents, rows);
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
        if (pos != null) Gadgets.lid(client.world, pos, false);
    }
}
