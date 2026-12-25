package com.example.schemwalk;

import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A pretend body with its own physics. The real player never moves. */
public final class Walker {
    public static boolean active;
    static boolean flying;
    private static Vec3d pos = Vec3d.ZERO, prev = Vec3d.ZERO;
    private static double vy;
    private static boolean onGround;
    private static ClientWorld world;

    static final ItemStack[] hotbar = new ItemStack[9];
    static { Arrays.fill(hotbar, ItemStack.EMPTY); }
    private static final List<ItemEntity> drops = new ArrayList<>();
    private static int nextId = -1000, useDelay, breakTicks;
    private static BlockPos breaking;

    static void toggle(MinecraftClient mc) {
        if (active) stop(mc); else start(mc);
    }

    static void start(MinecraftClient mc) {
        if (active || mc.player == null) return;
        world = mc.world;
        pos = prev = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        vy = 0;
        flying = false;
        mc.player.input = new Input(); // blank input: the real body stands still
        active = true;
    }

    static void stop(MinecraftClient mc) {
        if (!active) return;
        active = false;
        resetBreak();
        for (ItemEntity e : drops) world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        drops.clear();
        FakeWorld.hide(world); // hidden so your real body can never stand on fake blocks
        if (mc.player != null) mc.player.input = new KeyboardInput(mc.options);
    }

    public static Vec3d eye(float tick) {
        return prev.lerp(pos, tick).add(0, 1.62, 0);
    }

    public static BlockHitResult target(MinecraftClient mc) {
        Vec3d from = eye(mc.getRenderTickCounter().getTickProgress(true));
        Vec3d to = from.add(mc.player.getRotationVector().multiply(5));
        return mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
    }

    static void tick(MinecraftClient mc) {
        if (!active) return;
        if (mc.world != world || mc.player == null) { // left the server or changed dimension
            active = false;
            drops.clear();
            breaking = null;
            FakeWorld.forget();
            return;
        }
        if (mc.player.hurtTime > 0 || !mc.player.isAlive()) {
            stop(mc);
            if (mc.player != null) mc.player.sendMessage(Text.literal("Walk mode off: your real body took damage"), false);
            return;
        }
        FakeWorld.tick(world);
        move(mc);
        if (mc.currentScreen == null) interact(mc); else resetBreak();
        collect();
    }

    private static Box box(Vec3d p) {
        return new Box(p.x - 0.3, p.y, p.z - 0.3, p.x + 0.3, p.y + 1.8, p.z + 0.3);
    }

    private static Vec3d collide(Box b, Vec3d d) {
        List<VoxelShape> shapes = new ArrayList<>();
        world.getBlockCollisions(null, b.stretch(d)).forEach(shapes::add);
        double y = VoxelShapes.calculateMaxOffset(Direction.Axis.Y, b, shapes, d.y);
        b = b.offset(0, y, 0);
        double x = VoxelShapes.calculateMaxOffset(Direction.Axis.X, b, shapes, d.x);
        b = b.offset(x, 0, 0);
        double z = VoxelShapes.calculateMaxOffset(Direction.Axis.Z, b, shapes, d.z);
        return new Vec3d(x, y, z);
    }

    private static void move(MinecraftClient mc) {
        prev = pos;
        if (!world.isChunkLoaded(BlockPos.ofFloored(pos))) return;
        GameOptions o = mc.options;
        boolean free = mc.currentScreen == null;
        double f = 0, s = 0;
        if (free) {
            f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
            s = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
        }
        double yaw = Math.toRadians(mc.player.getYaw());
        Vec3d dir = new Vec3d(s * Math.cos(yaw) - f * Math.sin(yaw), 0, f * Math.cos(yaw) + s * Math.sin(yaw));
        double speed = o.sprintKey.isPressed() ? 0.28 : 0.216;
        if (flying) speed *= 2;
        if (dir.lengthSquared() > 0) dir = dir.normalize().multiply(speed);

        if (flying) {
            vy = !free ? 0 : o.jumpKey.isPressed() ? 0.4 : o.sneakKey.isPressed() ? -0.4 : 0;
        } else if (onGround && free && o.jumpKey.isPressed()) {
            vy = 0.42;
        } else {
            vy = (vy - 0.08) * 0.98;
        }

        Vec3d want = new Vec3d(dir.x, vy, dir.z);
        Vec3d got = collide(box(pos), want);
        boolean blocked = got.x != want.x || got.z != want.z;
        if (blocked && onGround) { // step up slabs and stairs
            Box raised = box(pos).offset(0, collide(box(pos), new Vec3d(0, 0.6, 0)).y, 0);
            Vec3d step = collide(raised, new Vec3d(dir.x, 0, dir.z));
            if (step.horizontalLengthSquared() > got.horizontalLengthSquared()) {
                double down = collide(raised.offset(step.x, 0, step.z), new Vec3d(0, -0.6, 0)).y;
                got = new Vec3d(step.x, raised.minY - pos.y + down, step.z);
            }
        }
        onGround = want.y < 0 && got.y != want.y;
        if (got.y != want.y) vy = 0;
        pos = pos.add(got);
        if (pos.y < world.getBottomY() - 10) {
            pos = prev = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
            vy = 0;
        }
    }

    private static void resetBreak() {
        if (breaking != null) world.setBlockBreakingInfo(-77, breaking, -1);
        breaking = null;
        breakTicks = 0;
    }

    private static void sound(BlockPos p, net.minecraft.sound.SoundEvent sound) {
        world.playSoundClient(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, sound, SoundCategory.BLOCKS, 1f, 0.8f, false);
    }

    private static void interact(MinecraftClient mc) {
        BlockHitResult hit = target(mc);
        boolean onBlock = hit.getType() == HitResult.Type.BLOCK;
        if (useDelay > 0) useDelay--;

        if (onBlock && mc.options.attackKey.isPressed() && FakeWorld.blocks.containsKey(hit.getBlockPos())) {
            BlockPos p = hit.getBlockPos();
            if (!p.equals(breaking)) { resetBreak(); breaking = p; }
            BlockState state = world.getBlockState(p);
            int needed = Math.max(4, Math.min(60, (int) (state.getBlock().getHardness() * 10)));
            world.setBlockBreakingInfo(-77, p, Math.min(9, ++breakTicks * 10 / needed));
            if (breakTicks >= needed) {
                sound(p, state.getSoundGroup().getBreakSound());
                world.addBlockBreakParticles(p, state);
                FakeWorld.remove(world, p);
                drop(p, new ItemStack(state.getBlock().asItem()));
                resetBreak();
            }
        } else {
            resetBreak();
        }

        ItemStack held = hotbar[mc.player.getInventory().getSelectedSlot()];
        if (onBlock && useDelay == 0 && mc.options.useKey.isPressed() && held.getItem() instanceof BlockItem item) {
            BlockPos p = hit.getBlockPos().offset(hit.getSide());
            Box cube = new Box(p);
            BlockState state = item.getBlock().getDefaultState();
            if (!cube.intersects(box(pos)) && !cube.intersects(mc.player.getBoundingBox()) && FakeWorld.place(world, p, state)) {
                sound(p, state.getSoundGroup().getPlaceSound());
                held.decrement(1);
                useDelay = 4;
            }
        }
    }

    private static void drop(BlockPos p, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemEntity e = new ItemEntity(world, p.getX() + 0.5, p.getY() + 0.25, p.getZ() + 0.5, stack);
        e.setId(nextId--);
        e.setVelocity(0, 0.15, 0);
        world.addEntity(e);
        drops.add(e);
    }

    private static void collect() {
        Box reach = box(pos).expand(1.2, 0.6, 1.2);
        drops.removeIf(e -> {
            if (e.age < 10 || !reach.intersects(e.getBoundingBox()) || !give(e.getStack())) return false;
            sound(BlockPos.ofFloored(pos), SoundEvents.ENTITY_ITEM_PICKUP);
            world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
    }

    private static boolean give(ItemStack stack) {
        for (ItemStack slot : hotbar) {
            if (slot.getItem() == stack.getItem() && slot.getCount() < slot.getMaxCount()) {
                slot.increment(1);
                return true;
            }
        }
        for (int i = 0; i < 9; i++) {
            if (hotbar[i].isEmpty()) {
                hotbar[i] = stack.copy();
                return true;
            }
        }
        return false;
    }
}
