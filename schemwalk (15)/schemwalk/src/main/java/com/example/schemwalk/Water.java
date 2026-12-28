package com.example.schemwalk;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Fake water: the client never ticks fluids, so flowing, bubbles and air are done here. */
final class Water {
    private static final int STEP = 5;      // ticks between flow steps, like real water
    private static final int LIMIT = 4000;  // most spots looked at per step

    private static Set<BlockPos> awake = new LinkedHashSet<>();
    private static int timer, air;
    private static boolean wasInWater;

    static void wake(BlockPos p) {
        awake.add(p.toImmutable());
        for (Direction d : Direction.values()) awake.add(p.offset(d).toImmutable());
    }

    static void clear() {
        awake.clear();
        wasInWater = false;
    }

    static boolean at(ClientWorld world, Vec3d p) {
        return world.getFluidState(BlockPos.ofFloored(p)).isIn(FluidTags.WATER);
    }

    private static boolean wet(BlockState state) {
        return state != null && state.getFluidState().isIn(FluidTags.WATER);
    }

    /** 0 for a source, 1-7 spreading sideways, 8 or more falling. */
    private static int level(BlockState state) {
        return state.isOf(Blocks.WATER) ? state.get(FluidBlock.LEVEL) : 0;
    }

    static void flow(ClientWorld world) {
        if (++timer < STEP) return;
        timer = 0;
        Map<BlockPos, BlockState> changes = new HashMap<>();
        var it = awake.iterator();
        for (int n = 0; n < LIMIT && it.hasNext(); n++) {
            BlockPos p = it.next();
            it.remove();
            BlockState now = FakeWorld.blocks.get(p); // only spots inside the fake area can change
            if (now == null) continue;
            boolean flowing = now.isOf(Blocks.WATER) && level(now) > 0;
            if (!now.isAir() && !flowing) continue;

            int next = -1;
            if (wet(FakeWorld.blocks.get(p.up()))) {
                next = 8;
            } else {
                for (Direction d : Direction.Type.HORIZONTAL) {
                    BlockPos side = p.offset(d);
                    BlockState neighbour = FakeWorld.blocks.get(side);
                    if (!wet(neighbour)) continue;
                    int l = level(neighbour);
                    BlockState under = FakeWorld.blocks.get(side.down());
                    // flowing water only spreads sideways once it has something under it
                    if (l > 0 && under != null && (under.isAir() || (wet(under) && level(under) > 0))) continue;
                    int spread = (l >= 8 ? 0 : l) + 1;
                    if (spread <= 7 && (next < 0 || spread < next)) next = spread;
                }
            }
            BlockState wanted = next < 0 ? Blocks.AIR.getDefaultState() : Blocks.WATER.getDefaultState().with(FluidBlock.LEVEL, next);
            if (wanted != now) changes.put(p, wanted);
        }
        changes.forEach((p, state) -> FakeWorld.change(world, p, state));
    }

    /** Splashes, bubbles, the air bar and drowning for the pretend body. */
    static void body(MinecraftClient mc, ClientWorld world, Vec3d feet, Vec3d eyes) {
        boolean inWater = at(world, feet.add(0, 0.4, 0));
        if (inWater && !wasInWater) {
            sound(world, feet, SoundEvents.ENTITY_PLAYER_SPLASH);
            for (int i = 0; i < 30; i++) bubble(world, feet.add(0, 0.3, 0), 0.5);
        }
        wasInWater = inWater;

        boolean under = at(world, eyes);
        if (inWater && world.getRandom().nextInt(under ? 3 : 8) == 0) bubble(world, feet.add(0, 0.9, 0), 0.35);
        if (under && world.getRandom().nextInt(200) == 0) sound(world, eyes, SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS);

        int max = mc.player.getMaxAir();
        air = under ? air - 1 : Math.min(max, air + 4);
        if (air <= -20) {
            air = 0;
            for (int i = 0; i < 8; i++) bubble(world, eyes, 0.4);
            Walker.damage(mc, 2, " drowned");
        }
        if (mc.player.isCreative() || mc.player.isSpectator()) air = max;
        mc.player.setAir(air); // the game draws the bubble bar, popping included, from this
    }

    static void start(MinecraftClient mc) {
        air = mc.player.getMaxAir();
        wasInWater = false;
    }

    private static void bubble(ClientWorld world, Vec3d at, double spread) {
        double x = at.x + (world.getRandom().nextDouble() - 0.5) * spread * 2;
        double y = at.y + (world.getRandom().nextDouble() - 0.5) * spread;
        double z = at.z + (world.getRandom().nextDouble() - 0.5) * spread * 2;
        world.addParticleClient(ParticleTypes.BUBBLE_COLUMN_UP, false, false, x, y, z, 0, 0.04, 0);
        if (world.getRandom().nextInt(4) == 0) world.addParticleClient(ParticleTypes.BUBBLE_POP, false, false, x, y + 0.3, z, 0, 0, 0);
    }

    private static void sound(ClientWorld world, Vec3d at, net.minecraft.sound.SoundEvent sound) {
        world.playSoundClient(at.x, at.y, at.z, sound, SoundCategory.PLAYERS, 0.6f, 1f, false);
    }
}
