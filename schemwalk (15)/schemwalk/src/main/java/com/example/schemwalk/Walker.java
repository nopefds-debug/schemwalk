package com.example.schemwalk;

import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.Blocks;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoubleBlockHalf;
import com.example.schemwalk.mixin.BlockItemInvoker;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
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
import java.util.HashMap;
import java.util.Map;
import java.util.List;

/** A pretend body with its own physics. The real player never moves. */
public final class Walker {
    public static boolean active;
    static boolean flying;
    private static Vec3d pos = Vec3d.ZERO, prev = Vec3d.ZERO;
    private static double vy;
    private static boolean onGround;
    private static ClientWorld world;

    // Fake items are written into your own hotbar. real[] remembers what was there; shown[] is what we put.
    private static final ItemStack[] real = new ItemStack[41];
    private static final ItemStack[] shown = new ItemStack[41];
    private static final List<ItemEntity> drops = new ArrayList<>();
    private static int nextId = -1000, useDelay, breakDelay;
    private static float progress;
    private static ItemStack breakTool = ItemStack.EMPTY;
    private static BlockPos breaking;
    private static float walked, prevWalked, strideNow, prevStride;
    private static double top, eyeHeight = 1.62, prevEyeHeight = 1.62;
    private static float fakeHealth, realHealth;
    private static int healTicks;
    public static int hurt;
    private static ItemStack[] creativeBefore;
    private static boolean useHeld, attackHeld;

    /** A menu the server opened (/ah, /sell, /orders): it must work for real. */
    public static boolean serverMenu(MinecraftClient mc) {
        return mc.currentScreen instanceof HandledScreen<?> && !(mc.currentScreen instanceof FakeMenu)
                && !(mc.currentScreen instanceof CreativeInventoryScreen);
    }

    /** True if this inventory slot is showing something you don't really have there. */
    public static boolean isFake(int i) {
        return i >= 0 && i < shown.length && shown[i] != null && !ItemStack.areEqual(shown[i], real[i]);
    }

    // the exact item each fake block was placed with, so breaking it gives the same stackable item back
    private static final Map<BlockPos, ItemStack> placed = new HashMap<>();

    static void forgetPlaced() {
        placed.clear();
    }

    private static ItemStack[] base; // your real inventory as of the last tick

    private static ItemStack realNow(MinecraftClient mc, int i) {
        return shown[i] != null ? real[i] : mc.player.getInventory().getStack(i);
    }

    /** New real items (auction buys, order pickups) join your matching stack on screen. */
    private static void arrivals(MinecraftClient mc) {
        // an item held on the cursor is only being moved, so wait until it is put down
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;
        ItemStack[] now = new ItemStack[41];
        for (int i = 0; i < 41; i++) now[i] = realNow(mc, i).copy();
        ItemStack[] old = base;
        base = now;
        if (old == null) return;

        for (int i = 0; i < 36; i++) {
            ItemStack got = now[i];
            if (got.isEmpty()) continue;
            boolean same = ItemStack.areItemsAndComponentsEqual(got, old[i]);
            int added = got.getCount() - (same ? old[i].getCount() : 0);
            // moving items between slots is not a gain, so also compare the totals
            added = Math.min(added, total(now, got) - total(old, got));
            // leave it where it landed if you can see it there and there's no other stack to join
            if (added <= 0 || (!isFake(i) && !partialStack(mc, got, i))) continue;

            // show that slot as it was before the item arrived, then add the item to the other stack
            ItemStack before = shown[i] != null ? shown[i] : old[i].copy();
            show(mc, i, before);
            for (int n = 0; n < added; n++) {
                if (!give(mc, got.copyWithCount(1))) break;
            }
            old[i] = now[i].copy();
        }
    }

    private static int total(ItemStack[] stacks, ItemStack kind) {
        int sum = 0;
        for (ItemStack s : stacks) {
            if (ItemStack.areItemsAndComponentsEqual(s, kind)) sum += s.getCount();
        }
        return sum;
    }

    private static boolean partialStack(MinecraftClient mc, ItemStack kind, int except) {
        for (int i = 0; i < 36; i++) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (i != except && ItemStack.areItemsAndComponentsEqual(s, kind) && s.getCount() < s.getMaxCount()) return true;
        }
        return false;
    }

    static void toggle(MinecraftClient mc) {
        if (active) stop(mc); else start(mc);
    }

    static void start(MinecraftClient mc) {
        if (active || mc.player == null) return;
        world = mc.world;
        pos = prev = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        vy = 0;
        flying = false;
        top = pos.y;
        hurt = healTicks = 0;
        walked = prevWalked = strideNow = prevStride = 0;
        fakeHealth = realHealth = mc.player.getHealth();
        Water.start(mc);
        base = null;
        Frames.show(world);
        DropperSetup.remove(world);
        mc.player.input = new Input(); // blank input: the real body stands still
        active = true;
    }

    /** Puts the pretend body somewhere without any pearl damage. */
    static Vec3d feet() {
        return pos;
    }

    static boolean grounded() {
        return onGround && !flying;
    }

    static void spawnAt(Vec3d to) {
        pos = prev = to;
        top = to.y;
        vy = 0;
    }

    static void stop(MinecraftClient mc) {
        if (!active) return;
        if (mc.currentScreen instanceof FakeMenu) mc.setScreen(null);
        if (mc.currentScreen instanceof CreativeInventoryScreen) mc.setScreen(null);
        if (creativeBefore != null && mc.player != null) record(mc, creativeBefore);
        creativeBefore = null;
        active = false;
        hurt = 0;
        if (mc.player != null) mc.player.setAir(mc.player.getMaxAir());
        if (mc.player != null && mc.player.getHealth() == fakeHealth) mc.player.setHealth(realHealth);
        resetBreak();
        EnderChest.reset();
        Pearls.clear(world);
        Frames.hide(world);
        Builder.finish(world);
        restoreHotbar(mc);
        for (ItemEntity e : drops) world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        drops.clear();
        FakeWorld.hide(world); // hidden so your real body can never stand on fake blocks
        if (mc.player != null) mc.player.input = new KeyboardInput(mc.options);
    }

    public static Vec3d eye(float tick) {
        return prev.lerp(pos, tick).add(0, prevEyeHeight + (eyeHeight - prevEyeHeight) * tick, 0);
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
            Pearls.clear(null);
            creativeBefore = null;
            Arrays.fill(shown, null);
            breaking = null;
            FakeWorld.forget();
            return;
        }
        if (mc.player.hurtTime > 0 || !mc.player.isAlive() || !health(mc)) {
            stop(mc);
            if (mc.player != null) mc.player.sendMessage(Text.literal("Walk mode off: your real body took damage"), false);
            return;
        }
        // inventory screens stay closed so fake items can't be clicked around on the server
        // the creative inventory edits slots itself, so compare before and after it
        if (mc.currentScreen instanceof CreativeInventoryScreen) {
            if (creativeBefore == null) creativeBefore = snapshot(mc);
            base = null;
        } else {
            if (creativeBefore != null) record(mc, creativeBefore);
            creativeBefore = null;
            keepHotbar(mc);
            arrivals(mc);
        }
        FakeWorld.tick(world);
        Gadgets.tick(world);
        Pearls.tick(mc, world);
        Builder.tick(world);
        DropperSetup.sync(mc, world);
        if (!Builder.busy()) Water.flow(world);
        Water.body(mc, world, pos, pos.add(0, eyeHeight, 0));
        move(mc);
        if (mc.currentScreen == null) interact(mc); else resetBreak();
        collect(mc);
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
        prevWalked = walked;
        prevStride = strideNow;
        prevEyeHeight = eyeHeight;
        boolean sneaking = !flying && mc.currentScreen == null && mc.options.sneakKey.isPressed();
        eyeHeight += ((sneaking ? 1.27 : 1.62) - eyeHeight) * 0.5;
        if (!world.isChunkLoaded(BlockPos.ofFloored(pos))) return;
        if (Builder.busy()) { // hold still in the middle while the blocks fall around you
            top = pos.y;
            vy = 0;
            return;
        }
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
        else if (sneaking) speed = 0.065;
        boolean swimming = !flying && Water.at(world, pos.add(0, 0.4, 0));
        if (swimming) speed = o.sprintKey.isPressed() ? 0.16 : 0.1;
        if (dir.lengthSquared() > 0) dir = dir.normalize().multiply(speed);
        if (swimming) { // the current carries you along
            BlockPos here = BlockPos.ofFloored(pos.add(0, 0.4, 0));
            dir = dir.add(world.getFluidState(here).getVelocity(world, here).multiply(0.05));
        }

        if (flying) {
            vy = !free ? 0 : o.jumpKey.isPressed() ? 0.4 : o.sneakKey.isPressed() ? -0.4 : 0;
        } else if (swimming) { // slow sinking; jump swims up, sneak dives
            vy = vy * 0.8 - 0.02;
            if (free && o.jumpKey.isPressed()) vy += 0.06;
            if (free && o.sneakKey.isPressed()) vy -= 0.04;
        } else if (onGround && free && o.jumpKey.isPressed()) {
            vy = 0.42;
        } else {
            vy = (vy - 0.08) * 0.98;
        }

        Vec3d want = new Vec3d(dir.x, vy, dir.z);
        Vec3d got = collide(box(pos), want);
        boolean blocked = got.x != want.x || got.z != want.z;
        if (blocked && swimming && free && o.jumpKey.isPressed()) vy = 0.3; // climb out at an edge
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
            top = pos.y;
            vy = 0;
        }
        double dist = Math.hypot(pos.x - prev.x, pos.z - prev.z);
        boolean walking = onGround && !flying;
        strideNow += ((walking ? (float) Math.min(0.1, dist) : 0f) - strideNow) * 0.4f;
        walked += (float) (dist * 0.6);
        if (walking && (int) walked != (int) prevWalked) {
            BlockState ground = world.getBlockState(BlockPos.ofFloored(pos.x, pos.y - 0.1, pos.z));
            if (!ground.isAir()) {
                world.playSoundClient(pos.x, pos.y, pos.z, ground.getSoundGroup().getStepSound(), SoundCategory.PLAYERS, 0.2f, 1f, false);
            }
        }
        fall(mc);
    }

    public static float distance(float tick) {
        return prevWalked + (walked - prevWalked) * tick;
    }

    public static float stride(float tick) {
        return prevStride + (strideNow - prevStride) * tick;
    }

    /** Fall damage on the pretend body: 1 point per block past three, like the game. */
    private static void fall(MinecraftClient mc) {
        boolean water = !world.getFluidState(BlockPos.ofFloored(pos)).isEmpty();
        if (flying || water) {
            top = pos.y;
            return;
        }
        if (!onGround) {
            top = Math.max(top, pos.y);
            return;
        }
        double height = top - pos.y;
        top = pos.y;
        if (height <= 3 || mc.player.isCreative() || mc.player.isSpectator()) return;
        BlockState ground = world.getBlockState(BlockPos.ofFloored(pos.x, pos.y - 0.1, pos.z));
        int damage = (int) Math.ceil(height - 3);
        if (ground.isOf(Blocks.HAY_BLOCK)) damage = (int) (damage * 0.2);
        if (ground.isOf(Blocks.SLIME_BLOCK)) damage = 0;
        if (damage <= 0) return;

        BlockPos at = BlockPos.ofFloored(pos);
        sound(at, damage > 4 ? SoundEvents.ENTITY_PLAYER_BIG_FALL : SoundEvents.ENTITY_PLAYER_SMALL_FALL);
        damage(mc, damage, " fell from a high place");
    }

    /** Uses up a totem held in either hand: pop animation, sound and particles. */
    private static boolean popTotem(MinecraftClient mc) {
        var inv = mc.player.getInventory();
        int slot = inv.getSelectedSlot();
        if (!inv.getStack(slot).isOf(Items.TOTEM_OF_UNDYING)) slot = 40; // off hand
        ItemStack totem = inv.getStack(slot);
        if (!totem.isOf(Items.TOTEM_OF_UNDYING)) return false;

        mc.gameRenderer.showFloatingItem(totem.copy());
        show(mc, slot, ItemStack.EMPTY); // your real totem comes back when walk mode ends
        fakeHealth = 1;
        healTicks = 0;
        sound(BlockPos.ofFloored(pos), SoundEvents.ITEM_TOTEM_USE);
        var random = world.getRandom();
        for (int i = 0; i < 120; i++) {
            world.addParticleClient(ParticleTypes.TOTEM_OF_UNDYING, false, false, pos.x, pos.y + 1, pos.z,
                    (random.nextDouble() - 0.5) * 0.8, random.nextDouble() * 0.6, (random.nextDouble() - 0.5) * 0.8);
        }
        return true;
    }

    static void damage(MinecraftClient mc, int amount, String death) {
        if (mc.player.isCreative() || mc.player.isSpectator()) return;
        sound(BlockPos.ofFloored(pos), SoundEvents.ENTITY_PLAYER_HURT);
        hurt = 10;
        fakeHealth -= amount;
        if (fakeHealth <= 0 && popTotem(mc)) {
            // saved by the totem
        } else if (fakeHealth <= 0) { // a pretend death: back to the start with full health
            fakeHealth = mc.player.getMaxHealth();
            pos = prev = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
            top = pos.y;
            vy = 0;
            mc.player.sendMessage(Text.literal(mc.player.getName().getString() + death), false);
        }
        mc.player.setHealth(fakeHealth);
    }

    static void teleport(MinecraftClient mc, Vec3d to) {
        // nudge upward if the landing spot clips into a slab or stair
        for (int i = 0; i < 10 && world.getBlockCollisions(null, box(to).contract(0.01)).iterator().hasNext(); i++) {
            to = to.add(0, 0.1, 0);
        }
        pos = prev = to;
        top = to.y;
        vy = 0;
        sound(BlockPos.ofFloored(pos), SoundEvents.ENTITY_PLAYER_TELEPORT);
        damage(mc, 5, " hit the ground too hard");
    }

    /** Returns false if your real body lost health. */
    private static boolean health(MinecraftClient mc) {
        float now = mc.player.getHealth();
        if (now != fakeHealth) { // the server sent your real health
            if (now < realHealth) {
                realHealth = now;
                fakeHealth = now;
                return false;
            }
            realHealth = now;
            mc.player.setHealth(fakeHealth);
        }
        if (hurt > 0) hurt--;
        if (fakeHealth < realHealth && ++healTicks >= 80) { // slowly heal back
            healTicks = 0;
            fakeHealth = Math.min(realHealth, fakeHealth + 1);
            mc.player.setHealth(fakeHealth);
        }
        return true;
    }

    private static void swing(MinecraftClient mc) {
        mc.player.swingHand(Hand.MAIN_HAND, false); // false: only on your screen, no packet
    }

    private static void resetBreak() {
        if (breaking != null) world.setBlockBreakingInfo(-77, breaking, -1);
        breaking = null;
        progress = 0;
    }

    static void sound(BlockPos p, net.minecraft.sound.SoundEvent sound) {
        world.playSoundClient(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, sound, SoundCategory.BLOCKS, 1f, 0.8f, false);
    }

    private static void interact(MinecraftClient mc) {
        BlockHitResult hit = target(mc);
        boolean onBlock = hit.getType() == HitResult.Type.BLOCK;
        if (useDelay > 0) useDelay--;
        if (breakDelay > 0) breakDelay--;
        if (mc.options.attackKey.isPressed()) swing(mc);
        boolean using = mc.options.useKey.isPressed();
        boolean attacking = mc.options.attackKey.isPressed();
        boolean punched = attacking && !attackHeld;
        attackHeld = attacking;

        // item frames come first when you are looking at one
        Vec3d from = eye(mc.getRenderTickCounter().getTickProgress(true));
        Vec3d to = from.add(mc.player.getRotationVector().multiply(5));
        double reach = onBlock ? hit.getPos().distanceTo(from) + 0.1 : 5;
        if (Frames.looking(from, to, reach)) {
            resetBreak();
            if (punched) Frames.punch(from, to, reach);
            if (using && !useHeld) {
                int i = mc.player.getInventory().getSelectedSlot();
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (Frames.click(from, to, reach, stack) && !mc.player.isCreative()) {
                    ItemStack left = stack.copy();
                    left.decrement(1);
                    show(mc, i, left.isEmpty() ? ItemStack.EMPTY : left);
                }
                swing(mc);
            }
            useHeld = using;
            return;
        }
        boolean clicked = using && !useHeld;
        useHeld = using;

        if (onBlock && breakDelay == 0 && mc.options.attackKey.isPressed() && FakeWorld.blocks.containsKey(hit.getBlockPos())) {
            BlockPos p = hit.getBlockPos();
            ItemStack tool = mc.player.getMainHandStack();
            // like vanilla, moving to another block or swapping tools starts over
            if (!p.equals(breaking) || tool != breakTool) {
                resetBreak();
                breaking = p;
                breakTool = tool;
            }
            BlockState state = world.getBlockState(p);
            // the game's own formula: tool, efficiency, haste, fatigue and so on
            float delta = state.calcBlockBreakingDelta(mc.player, world, p);
            progress += delta;
            world.setBlockBreakingInfo(-77, p, Math.min(9, (int) (progress * 10)));
            if (mc.player.isCreative() || progress >= 1f) {
                sound(p, state.getSoundGroup().getBreakSound());
                world.addBlockBreakParticles(p, state);
                boolean harvest = !state.isToolRequired() || tool.isSuitableFor(state);
                FakeWorld.remove(world, p);
                if (!(state.getBlock() instanceof ShulkerBoxBlock)) Gadgets.broken(p);
                updateNeighbors(p);
                Frames.supportBroken(p);
                ItemStack was = placed.remove(p);
                if (was == null || was.getItem() != state.getBlock().asItem()) was = new ItemStack(state.getBlock().asItem());
                if (state.getBlock() instanceof ShulkerBoxBlock) Gadgets.keep(p, was);
                if (!mc.player.isCreative() && harvest) drop(p, was);
                breakDelay = mc.player.isCreative() || delta < 1f ? 5 : 0;
                resetBreak();
            }
        } else {
            resetBreak();
        }

        if (!using) return;
        boolean gadget = clicked && onBlock && !mc.options.sneakKey.isPressed()
                && FakeWorld.blocks.containsKey(hit.getBlockPos()) && Gadgets.use(mc, world, hit.getBlockPos());
        if (gadget) {
            swing(mc);
            useDelay = 4;
            return;
        }
        int hand = mc.player.getInventory().getSelectedSlot();
        ItemStack inHand = mc.player.getInventory().getStack(hand);
        if (inHand.isOf(Items.ENDER_PEARL)) {
            if (useDelay > 0 || mc.currentScreen != null) return;
            Pearls.shoot(mc, world, inHand);
            ItemStack left = inHand.copy();
            if (!mc.player.isCreative()) left.decrement(1);
            show(mc, hand, left.isEmpty() ? ItemStack.EMPTY : left);
            swing(mc);
            useDelay = 20;
            return;
        }
        if (!onBlock) return;
        BlockPos at = hit.getBlockPos();
        if (useDelay > 0) return;
        int slot = mc.player.getInventory().getSelectedSlot();
        ItemStack held = mc.player.getInventory().getStack(slot);
        if (held.isOf(Items.ITEM_FRAME) || held.isOf(Items.GLOW_ITEM_FRAME)) {
            if (Frames.place(world, held, at, hit.getSide())) {
                ItemStack left = held.copy();
                if (!mc.player.isCreative()) left.decrement(1);
                show(mc, slot, left.isEmpty() ? ItemStack.EMPTY : left);
                swing(mc);
                useDelay = 4;
            }
            return;
        }
        if (held.getItem() instanceof BlockItem item && place(mc, item, held, hit)) {
            ItemStack left = held.copy();
            if (!mc.player.isCreative()) left.decrement(1);
            show(mc, slot, left.isEmpty() ? ItemStack.EMPTY : left);
            swing(mc);
            useDelay = 4;
        }
    }

    /** Places like the real game does, so facing, halves and wall versions come out right. */
    private static boolean place(MinecraftClient mc, BlockItem item, ItemStack held, BlockHitResult hit) {
        ItemPlacementContext context = new ItemPlacementContext(mc.player, Hand.MAIN_HAND, held, hit);
        if (!context.canPlace()) return false;
        BlockPos p = context.getBlockPos();
        BlockState state = ((BlockItemInvoker) item).schemwalk$placementState(context);
        if (state == null) return false;
        Box cube = new Box(p);
        boolean solid = !state.getCollisionShape(world, p).isEmpty();
        if (solid && (cube.intersects(box(pos)) || cube.intersects(mc.player.getBoundingBox()))) return false;

        BlockPos second = null; // doors, tall plants and beds take two blocks
        BlockState other = null;
        if (state.contains(Properties.DOUBLE_BLOCK_HALF)) {
            second = p.up();
            other = state.with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        } else if (state.getBlock() instanceof BedBlock) {
            second = p.offset(state.get(Properties.HORIZONTAL_FACING));
            other = state.with(Properties.BED_PART, BedPart.HEAD);
        }
        if (second != null && !world.getBlockState(second).isReplaceable()) return false;
        if (!FakeWorld.place(world, p, state)) return false;
        placed.put(p.toImmutable(), held.copyWithCount(1));
        if (state.getBlock() instanceof ShulkerBoxBlock) Gadgets.placed(p, held);
        if (second != null) FakeWorld.place(world, second, other);
        sound(p, state.getSoundGroup().getPlaceSound());
        updateNeighbors(p);
        return true;
    }

    /** Lets fences, panes, stairs and the like reconnect. */
    private static void updateNeighbors(BlockPos p) {
        for (Direction d : Direction.values()) {
            BlockPos n = p.offset(d);
            if (!FakeWorld.blocks.containsKey(n)) continue;
            BlockState now = world.getBlockState(n);
            BlockState next = Block.postProcessState(now, world, n);
            if (next != now && !next.isAir()) FakeWorld.change(world, n, next);
        }
    }

    private static void drop(BlockPos p, ItemStack stack) {
        if (stack.isEmpty()) return;
        spawn(new Vec3d(p.getX() + 0.5, p.getY() + 0.25, p.getZ() + 0.5), new Vec3d(0, 0.15, 0), stack);
    }

    static void spawn(Vec3d at, Vec3d velocity, ItemStack stack) {
        ItemEntity e = new ItemEntity(world, at.x, at.y, at.z, stack);
        e.setId(nextId--);
        e.setVelocity(velocity);
        world.addEntity(e);
        drops.add(e);
    }

    private static void collect(MinecraftClient mc) {
        Box reach = box(pos).expand(1.2, 0.6, 1.2);
        drops.removeIf(e -> {
            if (e.age < 10 || !reach.intersects(e.getBoundingBox())) return false;
            ItemStack rest = e.getStack().copy();
            while (!rest.isEmpty()) { // a stack can hold more than one item
                ItemStack one = rest.copy();
                one.setCount(1);
                if (!give(mc, one)) break;
                rest.decrement(1);
            }
            if (!rest.isEmpty()) {
                e.setStack(rest);
                return false;
            }
            sound(BlockPos.ofFloored(pos), SoundEvents.ENTITY_ITEM_PICKUP);
            world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
    }

    static ItemStack[] snapshot(MinecraftClient mc) {
        ItemStack[] copy = new ItemStack[41];
        for (int i = 0; i < 41; i++) copy[i] = mc.player.getInventory().getStack(i).copy();
        return copy;
    }

    /** Remembers the real item in any slot a menu click changed, so it can be restored. */
    static void record(MinecraftClient mc, ItemStack[] before) {
        for (int i = 0; i < 41; i++) {
            ItemStack now = mc.player.getInventory().getStack(i);
            if (ItemStack.areEqual(before[i], now)) continue;
            if (shown[i] == null) real[i] = before[i];
            shown[i] = now;
        }
    }

    static boolean give(MinecraftClient mc, ItemStack stack) {
        var inv = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack now = inv.getStack(i);
            if (ItemStack.areItemsAndComponentsEqual(now, stack) && now.getCount() < now.getMaxCount()) {
                ItemStack more = now.copy();
                more.increment(1);
                show(mc, i, more);
                return true;
            }
        }
        for (int i = 0; i < 36; i++) {
            if (inv.getStack(i).isEmpty()) {
                show(mc, i, stack.copy());
                return true;
            }
        }
        return false;
    }

    static void show(MinecraftClient mc, int i, ItemStack stack) {
        if (shown[i] == null) real[i] = mc.player.getInventory().getStack(i);
        shown[i] = stack;
        mc.player.getInventory().setStack(i, stack);
    }

    /** If the server resends a slot, remember the new real item and put the fake one back. */
    private static void keepHotbar(MinecraftClient mc) {
        for (int i = 0; i < 41; i++) {
            ItemStack now = mc.player.getInventory().getStack(i);
            if (shown[i] != null && now != shown[i]) {
                real[i] = now;
                mc.player.getInventory().setStack(i, shown[i]);
            }
        }
    }

    private static void restoreHotbar(MinecraftClient mc) {
        if (mc.player != null) {
            keepHotbar(mc);
            for (int i = 0; i < 41; i++) {
                if (shown[i] != null) mc.player.getInventory().setStack(i, real[i]);
            }
        }
        Arrays.fill(shown, null);
    }
}
