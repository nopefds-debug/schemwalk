package com.example.schemwalk;

import com.example.schemwalk.mixin.ItemDisplayInvoker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Puddle splashes under your feet when you step or land. Works in normal play and walk mode. */
final class Puddle {
    private static Vec3d last;
    private static boolean wasGrounded = true;
    private static double walked;
    private static ClientWorld poolWorld;
    private static final String[] SIZES = {"big", "mid", "small"};
    private static final List<Pool> pools = new ArrayList<>();
    private static int nextId = -3_000_000;

    private static final class Pool {
        final DisplayEntity.ItemDisplayEntity entity;
        int size, age;

        Pool(DisplayEntity.ItemDisplayEntity entity, int size) {
            this.entity = entity;
            this.size = size;
        }
    }

    static void tick(MinecraftClient mc) {
        if (mc.world != poolWorld) { // puddles belong to the world they were made in
            pools.clear();
            poolWorld = mc.world;
        }
        if (mc.world != null && !mc.isPaused()) age(mc.world);
        if (!Settings.puddle() || mc.player == null || mc.world == null || mc.isPaused()) {
            last = null;
            return;
        }
        Vec3d pos = Walker.active ? Walker.feet() : new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        boolean grounded = Walker.active ? Walker.grounded() : mc.player.isOnGround();
        if (last == null || last.squaredDistanceTo(pos) > 16) { // just turned on or teleported
            last = pos;
            wasGrounded = grounded;
            return;
        }
        if (grounded && !wasGrounded) {
            splash(mc.world, pos, true, 0.6f);
        } else if (grounded) {
            walked += Math.hypot(pos.x - last.x, pos.z - last.z);
            if (walked > 1.4) {
                walked = 0;
                splash(mc.world, pos, false, 0.25f);
            }
        }
        last = pos;
        wasGrounded = grounded;
    }

    /** Leaves a pool of water that ripples, then dries up by shrinking. */
    private static void splash(ClientWorld world, Vec3d at, boolean big, float volume) {
        DisplayEntity.ItemDisplayEntity e = new DisplayEntity.ItemDisplayEntity(EntityType.ITEM_DISPLAY, world);
        e.setId(nextId--);
        // a tiny random height stops overlapping puddles from flickering
        e.setPosition(at.x, at.y + 0.01 + world.getRandom().nextFloat() * 0.008, at.z);
        e.setYaw(world.getRandom().nextFloat() * 360);
        Pool pool = new Pool(e, big ? 0 : 1);
        setSize(e, pool.size);
        world.addEntity(e);
        pools.add(pool);
        if (pools.size() > 24) remove(world, pools.get(0));

        int drops = big ? 24 : 6;
        for (int i = 0; i < drops; i++) {
            double a = Math.PI * 2 * i / drops, r = big ? 0.6 : 0.25;
            world.addParticleClient(ParticleTypes.SPLASH, false, false,
                    at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r, 0, 0, 0);
        }
        float pitch = 1.2f + world.getRandom().nextFloat() * 0.4f;
        world.playSoundClient(at.x, at.y, at.z, SoundEvents.ENTITY_PLAYER_SPLASH, SoundCategory.PLAYERS, volume, pitch, false);
    }

    private static void setSize(DisplayEntity.ItemDisplayEntity e, int size) {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("schemwalk", "puddle_" + SIZES[size]));
        ((ItemDisplayInvoker) e).schemwalk$setItemStack(stack);
    }

    private static void age(ClientWorld world) {
        for (Pool p : new ArrayList<>(pools)) {
            p.age++;
            if (p.age > 120) {
                remove(world, p);
            } else if (p.age % 40 == 0 && p.size < SIZES.length - 1) {
                setSize(p.entity, ++p.size);
            }
        }
    }

    private static void remove(ClientWorld world, Pool p) {
        world.removeEntity(p.entity.getId(), Entity.RemovalReason.DISCARDED);
        pools.remove(p);
    }
}
