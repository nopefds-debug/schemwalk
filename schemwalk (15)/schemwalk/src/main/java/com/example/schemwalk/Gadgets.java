package com.example.schemwalk;

import net.minecraft.block.BlockState;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.DispenserBlock;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pretend levers, buttons, dispensers and droppers. */
final class Gadgets {
    private static final Map<BlockPos, SimpleInventory> contents = new HashMap<>();
    private static final Map<BlockPos, Integer> pressed = new HashMap<>();

    static SimpleInventory inventory(BlockPos pos) {
        return inventory(pos, 9);
    }

    static SimpleInventory inventory(BlockPos pos, int size) {
        return contents.computeIfAbsent(pos.toImmutable(), p -> new SimpleInventory(size));
    }

    /** Plays the real shulker lid animation and sound. */
    static void lid(ClientWorld world, BlockPos pos, boolean open) {
        if (world == null) return;
        BlockEntity entity = world.getBlockEntity(pos);
        if (entity instanceof EnderChestBlockEntity) {
            entity.onSyncedBlockEvent(1, open ? 1 : 0);
            Walker.sound(pos, open ? SoundEvents.BLOCK_ENDER_CHEST_OPEN : SoundEvents.BLOCK_ENDER_CHEST_CLOSE);
        } else if (entity instanceof ShulkerBoxBlockEntity) {
            entity.onSyncedBlockEvent(1, open ? 1 : 0);
            Walker.sound(pos, open ? SoundEvents.BLOCK_SHULKER_BOX_OPEN : SoundEvents.BLOCK_SHULKER_BOX_CLOSE);
        }
    }

    static void forget(BlockPos pos) {
        contents.remove(pos);
    }

    static void clear() {
        contents.clear();
        pressed.clear();
    }

    /** Returns true if the right click was used up by a gadget. */
    static boolean use(MinecraftClient mc, ClientWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof EnderChestBlock) {
            EnderChest.open(mc, pos.toImmutable());
            return true;
        }
        if (state.getBlock() instanceof ShulkerBoxBlock) {
            lid(world, pos, true);
            mc.setScreen(new ShulkerScreen(mc.player.getInventory(), inventory(pos, 27), state.getBlock().getName(), pos));
            return true;
        }
        if (state.getBlock() instanceof DispenserBlock) { // droppers are a kind of dispenser
            mc.setScreen(new DispenserScreen(mc.player.getInventory(), inventory(pos), state.getBlock().getName()));
            return true;
        }
        if (state.getBlock() instanceof TrapdoorBlock) {
            boolean open = !state.get(Properties.OPEN);
            FakeWorld.change(world, pos, state.with(Properties.OPEN, open));
            Walker.sound(pos, open ? SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN : SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE);
            Pearls.trigger(mc, world, pos);
            return true;
        }
        if (state.getBlock() instanceof LeverBlock) {
            boolean on = !state.get(Properties.POWERED);
            FakeWorld.change(world, pos, state.with(Properties.POWERED, on));
            Walker.sound(pos, SoundEvents.BLOCK_LEVER_CLICK);
            if (on) fire(world, pos);
            Pearls.trigger(mc, world, pos);
            return true;
        }
        if (state.getBlock() instanceof ButtonBlock) {
            if (!state.get(Properties.POWERED)) {
                FakeWorld.change(world, pos, state.with(Properties.POWERED, true));
                Walker.sound(pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON);
                pressed.put(pos.toImmutable(), 20);
                fire(world, pos);
                Pearls.trigger(mc, world, pos);
            }
            return true;
        }
        return false;
    }

    static void tick(ClientWorld world) {
        List<BlockPos> done = new ArrayList<>();
        pressed.replaceAll((p, t) -> t - 1);
        pressed.forEach((p, t) -> { if (t <= 0) done.add(p); });
        for (BlockPos p : done) {
            pressed.remove(p);
            BlockState state = world.getBlockState(p);
            if (state.getBlock() instanceof ButtonBlock) FakeWorld.change(world, p, state.with(Properties.POWERED, false));
        }
    }

    /** Fires every fake dispenser or dropper up to two blocks from the lever or button. */
    private static void fire(ClientWorld world, BlockPos from) {
        for (BlockPos p : BlockPos.iterate(from.add(-2, -2, -2), from.add(2, 2, 2))) {
            if (p.getManhattanDistance(from) <= 2 && FakeWorld.blocks.containsKey(p)
                    && world.getBlockState(p).getBlock() instanceof DispenserBlock) {
                eject(world, p.toImmutable());
            }
        }
    }

    private static void eject(ClientWorld world, BlockPos pos) {
        SimpleInventory slots = inventory(pos);
        List<Integer> full = new ArrayList<>();
        for (int i = 0; i < 9; i++) if (!slots.getStack(i).isEmpty()) full.add(i);
        if (full.isEmpty()) {
            Walker.sound(pos, SoundEvents.BLOCK_DISPENSER_FAIL);
            return;
        }
        int i = full.get(world.random.nextInt(full.size()));
        ItemStack one = slots.getStack(i).copy();
        one.setCount(1);
        slots.getStack(i).decrement(1);
        Direction face = world.getBlockState(pos).get(DispenserBlock.FACING);
        Vec3d out = new Vec3d(face.getOffsetX(), face.getOffsetY(), face.getOffsetZ());
        Walker.spawn(Vec3d.ofCenter(pos).add(out.multiply(0.7)), out.multiply(0.25).add(0, 0.1, 0), one);
        Walker.sound(pos, SoundEvents.BLOCK_DISPENSER_DISPENSE);
    }

    /** Puts the items saved on a shulker item back inside when it is placed. */
    static void placed(BlockPos pos, ItemStack item) {
        DefaultedList<ItemStack> saved = DefaultedList.ofSize(27, ItemStack.EMPTY);
        item.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT).copyTo(saved);
        SimpleInventory box = inventory(pos, 27);
        for (int i = 0; i < 27; i++) box.setStack(i, saved.get(i));
    }

    /** Writes a broken shulker's contents onto the item it drops. */
    static void keep(BlockPos pos, ItemStack drop) {
        SimpleInventory box = contents.remove(pos);
        if (box == null) return; // never opened or filled here, so the item keeps what it had
        List<ItemStack> items = new ArrayList<>();
        boolean any = false;
        for (int i = 0; i < box.size(); i++) {
            items.add(box.getStack(i).copy());
            any |= !box.getStack(i).isEmpty();
        }
        if (any) drop.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(items));
        else drop.remove(DataComponentTypes.CONTAINER); // empty boxes stay stackable with each other
    }

    /** A broken dispenser spills what was inside. */
    static void broken(BlockPos pos) {
        SimpleInventory slots = contents.remove(pos);
        if (slots == null) return;
        for (int i = 0; i < slots.size(); i++) {
            ItemStack s = slots.getStack(i);
            if (!s.isEmpty()) Walker.spawn(Vec3d.ofCenter(pos), new Vec3d(0, 0.2, 0), s);
        }
    }
}
