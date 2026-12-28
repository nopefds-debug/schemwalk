package com.example.schemwalk;

import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/** Pretend ender pearls: they fly like real ones and move only the pretend body. */
final class Pearls {
    private static final class Pearl {
        EnderPearlEntity entity;
        Vec3d pos, velocity;
        int age;
    }

    private static final List<Pearl> flying = new ArrayList<>();
    private static int nextId = -500_000;
    private static Pearl stasis; // the one pearl floating in water, waiting for its trigger
    private static int bob;

    static void shoot(MinecraftClient mc, ClientWorld world, ItemStack held) {
        Pearl p = new Pearl();
        p.pos = Walker.eye(1f).add(0, -0.1, 0);
        p.velocity = mc.player.getRotationVector().multiply(1.5);
        p.entity = new EnderPearlEntity(world, mc.player, held.copyWithCount(1));
        p.entity.setId(nextId--);
        p.entity.setNoGravity(true); // moved by hand below
        p.entity.setVelocity(Vec3d.ZERO);
        p.entity.setPosition(p.pos.x, p.pos.y, p.pos.z);
        world.addEntity(p.entity);
        flying.add(p);
        Walker.sound(BlockPos.ofFloored(p.pos), SoundEvents.ENTITY_ENDER_PEARL_THROW);
    }

    static void tick(MinecraftClient mc, ClientWorld world) {
        if (stasis != null) { // bobs in place
            double y = stasis.pos.y + Math.sin(++bob * 0.12) * 0.08;
            stasis.entity.setVelocity(Vec3d.ZERO);
            stasis.entity.setPosition(stasis.pos.x, y, stasis.pos.z);
        }
        for (Pearl p : new ArrayList<>(flying)) {
            Vec3d next = p.pos.add(p.velocity);
            BlockHitResult hit = world.raycast(new RaycastContext(p.pos, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
            if (hit.getType() == HitResult.Type.BLOCK) {
                remove(world, p);
                Vec3d at = hit.getPos();
                Direction side = hit.getSide();
                if (side.getAxis().isHorizontal()) at = at.add(side.getOffsetX() * 0.31, 0, side.getOffsetZ() * 0.31);
                if (side == Direction.DOWN) at = at.add(0, -1.81, 0);
                Walker.teleport(mc, at);
                continue;
            }
            if (Water.at(world, next)) { // caught in water: hold it instead of teleporting
                if (stasis != null) world.removeEntity(stasis.entity.getId(), Entity.RemovalReason.DISCARDED);
                flying.remove(p);
                p.pos = next;
                p.entity.setPosition(next.x, next.y, next.z);
                stasis = p;
                Walker.sound(BlockPos.ofFloored(next), SoundEvents.ENTITY_GENERIC_SPLASH);
                mc.player.sendMessage(net.minecraft.text.Text.literal("Pearl set"), true);
                continue;
            }
            if (++p.age > 200) {
                remove(world, p);
                continue;
            }
            p.pos = next;
            p.entity.setVelocity(Vec3d.ZERO);
            p.entity.setPosition(next.x, next.y, next.z);
            p.velocity = p.velocity.multiply(0.99).add(0, -0.03, 0);
        }
    }

    /** A lever, button or trapdoor within 4 blocks of the floating pearl pulls you to it. */
    static void trigger(MinecraftClient mc, ClientWorld world, BlockPos from) {
        if (stasis == null || !from.isWithinDistance(BlockPos.ofFloored(stasis.pos), 4)) return;
        Vec3d to = stasis.pos;
        world.removeEntity(stasis.entity.getId(), Entity.RemovalReason.DISCARDED);
        stasis = null;
        Walker.teleport(mc, to);
    }

    private static void remove(ClientWorld world, Pearl p) {
        world.removeEntity(p.entity.getId(), Entity.RemovalReason.DISCARDED);
        flying.remove(p);
    }

    static void clear(ClientWorld world) {
        if (world != null) for (Pearl p : new ArrayList<>(flying)) remove(world, p);
        if (world != null && stasis != null) world.removeEntity(stasis.entity.getId(), Entity.RemovalReason.DISCARDED);
        stasis = null;
        flying.clear();
    }
}
