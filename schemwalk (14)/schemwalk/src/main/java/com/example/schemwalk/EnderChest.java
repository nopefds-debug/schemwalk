package com.example.schemwalk;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** A ghost copy of your ender chest, remembered from the last time you opened the real one. */
final class EnderChest {
    private static SimpleInventory seen;  // what the server showed you
    private static SimpleInventory ghost; // the copy you can take fake items from
    private static Text title = Text.literal("Ender Chest");
    private static boolean pending;

    /** Returns false to keep /ec on your computer while walking. */
    static boolean command(String command) {
        String verb = command.trim().split("\\s+")[0].toLowerCase();
        if (!Walker.active || !(verb.equals("ec") || verb.equals("enderchest"))) return true;
        pending = true; // opened next tick, after the chat box has closed
        return false;
    }

    static void tick(MinecraftClient mc) {
        if (pending && mc.currentScreen == null) {
            pending = false;
            if (Walker.active) open(mc, null);
        }
        // while not walking, copy the real ender chest whenever it is open
        if (Walker.active || !(mc.currentScreen instanceof GenericContainerScreen screen)) return;
        String name = screen.getTitle().getString().toLowerCase();
        if (!name.contains("ender") && !name.contains("ᴇɴᴅᴇʀ")) return;
        var real = screen.getScreenHandler().getInventory();
        seen = new SimpleInventory(real.size());
        for (int i = 0; i < real.size(); i++) seen.setStack(i, real.getStack(i).copy());
        title = screen.getTitle();
    }

    static void open(MinecraftClient mc, BlockPos pos) {
        if (seen == null) {
            mc.player.sendMessage(Text.literal("Turn walk mode off and open your real /ec once first"), false);
            return;
        }
        if (ghost == null) {
            ghost = new SimpleInventory(seen.size());
            for (int i = 0; i < seen.size(); i++) ghost.setStack(i, seen.getStack(i).copy());
        }
        if (pos != null) Gadgets.lid(mc.world, pos, true);
        else Walker.sound(BlockPos.ofFloored(Walker.feet()), SoundEvents.BLOCK_ENDER_CHEST_OPEN);
        mc.setScreen(new EnderScreen(mc.player.getInventory(), ghost, title, pos));
    }

    /** Puts everything back for next time. */
    static void reset() {
        ghost = null;
        pending = false;
    }
}
