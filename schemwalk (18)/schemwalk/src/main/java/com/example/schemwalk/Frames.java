package com.example.schemwalk;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.GlowItemFrameEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Pretend item frames. Like the fake blocks, they are only visible in walk mode. */
final class Frames {
    private static final class Frame {
        BlockPos pos;
        Direction side;
        ItemStack self;                 // the frame item itself, so it restacks
        ItemStack held = ItemStack.EMPTY;
        int rotation;
        boolean fixed;                  // part of the dropper setup
        ItemFrameEntity entity;
    }

    private static final List<Frame> frames = new ArrayList<>();
    private static int nextId = -4_000_000;

    private static void spawn(ClientWorld world, Frame f) {
        f.entity = f.self.isOf(Items.GLOW_ITEM_FRAME)
                ? new GlowItemFrameEntity(world, f.pos, f.side)
                : new ItemFrameEntity(world, f.pos, f.side);
        f.entity.setId(nextId--);
        f.entity.setHeldItemStack(f.held.copy(), false);
        f.entity.setRotation(f.rotation);
        world.addEntity(f.entity);
    }

    static boolean place(ClientWorld world, ItemStack item, BlockPos support, Direction side) {
        BlockPos pos = support.offset(side);
        if (world.getBlockState(support).isAir() || !world.getBlockState(pos).isReplaceable()) return false;
        for (Frame f : frames) {
            if (f.pos.equals(pos) && f.side == side) return false;
        }
        Frame f = new Frame();
        f.pos = pos.toImmutable();
        f.side = side;
        f.self = item.copyWithCount(1);
        spawn(world, f);
        frames.add(f);
        Walker.sound(pos, SoundEvents.ENTITY_ITEM_FRAME_PLACE);
        return true;
    }

    /** A frame holding a mapart that belongs to the dropper setup. */
    static void placeMap(ClientWorld world, ItemStack map, BlockPos support, Direction side) {
        if (map.isEmpty() || !place(world, new ItemStack(Items.ITEM_FRAME), support, side)) return;
        Frame f = frames.get(frames.size() - 1);
        f.fixed = true;
        f.held = map;
        f.entity.setHeldItemStack(map.copy(), false);
    }

    static void removeFixed(ClientWorld world) {
        for (Frame f : new ArrayList<>(frames)) {
            if (!f.fixed) continue;
            world.removeEntity(f.entity.getId(), Entity.RemovalReason.DISCARDED);
            frames.remove(f);
        }
    }

    /** The frame the player is looking at, if it is closer than the given distance. */
    private static Frame aimed(Vec3d from, Vec3d to, double max) {
        Frame best = null;
        for (Frame f : frames) {
            var hit = f.entity.getBoundingBox().expand(0.02).raycast(from, to);
            if (hit.isPresent() && hit.get().distanceTo(from) <= max) {
                max = hit.get().distanceTo(from);
                best = f;
            }
        }
        return best;
    }

    static boolean looking(Vec3d from, Vec3d to, double max) {
        return aimed(from, to, max) != null;
    }

    /** Left click: knock the item out first, then the frame. */
    static void punch(Vec3d from, Vec3d to, double max) {
        Frame f = aimed(from, to, max);
        if (f == null) return;
        if (!f.held.isEmpty()) {
            Walker.spawn(f.entity.getBoundingBox().getCenter(), new Vec3d(0, 0.15, 0), f.held);
            f.held = ItemStack.EMPTY;
            f.entity.setHeldItemStack(ItemStack.EMPTY, false);
            Walker.sound(f.pos, SoundEvents.ENTITY_ITEM_FRAME_REMOVE_ITEM);
        } else {
            pop(f);
        }
    }

    /** Right click: put the held item in, or rotate what is there. Returns true if an item was used. */
    static boolean click(Vec3d from, Vec3d to, double max, ItemStack hand) {
        Frame f = aimed(from, to, max);
        if (f == null) return false;
        if (f.held.isEmpty()) {
            if (hand.isEmpty()) return false;
            f.held = hand.copyWithCount(1);
            f.entity.setHeldItemStack(f.held.copy(), false);
            Walker.sound(f.pos, SoundEvents.ENTITY_ITEM_FRAME_ADD_ITEM);
            return true;
        }
        f.rotation = (f.rotation + 1) % 8;
        f.entity.setRotation(f.rotation);
        Walker.sound(f.pos, SoundEvents.ENTITY_ITEM_FRAME_ROTATE_ITEM);
        return false;
    }

    private static void pop(Frame f) {
        frames.remove(f);
        Vec3d at = f.entity.getBoundingBox().getCenter();
        MinecraftClient.getInstance().world.removeEntity(f.entity.getId(), Entity.RemovalReason.DISCARDED);
        Walker.spawn(at, new Vec3d(0, 0.15, 0), f.self);
        if (!f.held.isEmpty()) Walker.spawn(at, new Vec3d(0, 0.2, 0), f.held);
        Walker.sound(f.pos, SoundEvents.ENTITY_ITEM_FRAME_BREAK);
    }

    /** Frames hanging on a block that was just broken fall off. */
    static void supportBroken(BlockPos support) {
        for (Frame f : new ArrayList<>(frames)) {
            if (f.pos.offset(f.side.getOpposite()).equals(support)) pop(f);
        }
    }

    static void show(ClientWorld world) {
        for (Frame f : frames) spawn(world, f);
    }

    static void hide(ClientWorld world) {
        for (Frame f : frames) world.removeEntity(f.entity.getId(), Entity.RemovalReason.DISCARDED);
    }

    static void clear() {
        frames.clear();
    }
}
