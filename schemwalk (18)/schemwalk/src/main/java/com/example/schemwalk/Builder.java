package com.example.schemwalk;

import com.example.schemwalk.mixin.FallingBlockInvoker;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Drops the build out of the sky, bottom layer first. */
final class Builder {
    private static final int DURATION = 90; // ticks spent launching blocks (about 4.5 seconds)
    private static final int HEIGHT = 16;    // how far above its spot a block appears
    private static final int VISIBLE = 8;    // most falling blocks launched per tick

    private record Block(BlockPos pos, BlockState state) {}

    private static final class Falling {
        List<Block> blocks = new ArrayList<>(); // lands together
        List<FallingBlockEntity> entities = new ArrayList<>();
        int age;
    }

    private static final ArrayDeque<Block> waiting = new ArrayDeque<>();
    private static final List<Falling> falling = new ArrayList<>();
    private static int landed, perTick, total, nextId = -2_000_000;

    static void start(Map<BlockPos, BlockState> build) {
        waiting.clear();
        falling.clear();
        build.entrySet().stream()
                .map(e -> new Block(e.getKey(), e.getValue()))
                .sorted(Comparator.<Block>comparingInt(b -> b.pos.getY())
                        .thenComparingInt(b -> b.pos.getX() + b.pos.getZ()))
                .forEach(waiting::add);
        total = waiting.size();
        perTick = Math.max(1, (total + DURATION - 1) / DURATION);
    }

    static void tick(ClientWorld world) {
        if (!waiting.isEmpty()) {
            Falling group = new Falling();
            for (int i = 0; i < perTick && !waiting.isEmpty(); i++) {
                Block b = waiting.poll();
                group.blocks.add(b);
                if (i < VISIBLE) {
                    FallingBlockEntity e = FallingBlockInvoker.schemwalk$create(world,
                            b.pos.getX() + 0.5, b.pos.getY() + HEIGHT, b.pos.getZ() + 0.5, b.state);
                    e.setId(nextId--);
                    e.setNoGravity(true); // moved by hand below
                    world.addEntity(e);
                    group.entities.add(e);
                }
            }
            falling.add(group);
        }

        for (Iterator<Falling> it = falling.iterator(); it.hasNext(); ) {
            Falling group = it.next();
            group.age++;
            double drop = 0.15 * group.age * group.age; // speeds up as it falls
            if (drop >= HEIGHT) {
                land(world, group);
                chime(world, group.blocks.get(0));
                it.remove();
                continue;
            }
            for (int i = 0; i < group.entities.size(); i++) {
                BlockPos p = group.blocks.get(i).pos;
                group.entities.get(i).setPosition(p.getX() + 0.5, p.getY() + HEIGHT - drop, p.getZ() + 0.5);
            }
        }
    }

    private static void land(ClientWorld world, Falling group) {
        for (FallingBlockEntity e : group.entities) world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        for (Block b : group.blocks) FakeWorld.put(world, b.pos, b.state);
        Block first = group.blocks.get(0);
        world.addBlockBreakParticles(first.pos, first.state);
    }

    /** A soft block thud, plus a crystal chime that climbs in pitch as the build fills in. */
    private static void chime(ClientWorld world, Block b) {
        boolean last = waiting.isEmpty() && falling.size() == 1;
        if (++landed % 2 != 0 && !last) return; // every other wave, so it doesn't turn into noise
        float done = total == 0 ? 1f : 1f - (float) waiting.size() / total;
        play(world, b.pos, b.state.getSoundGroup().getPlaceSound(), 1.5f, 1f);
        play(world, b.pos, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 0.6f + done);
        if (last) play(world, b.pos, SoundEvents.ENTITY_PLAYER_LEVELUP, 2f, 1f);
    }

    private static void play(ClientWorld world, BlockPos p, SoundEvent sound, float volume, float pitch) {
        world.playSoundClient(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, sound, SoundCategory.BLOCKS, volume, pitch, false);
    }

    /** Places everything that is still in the air, used when walk mode is turned off early. */
    static void finish(ClientWorld world) {
        for (Falling group : falling) land(world, group);
        falling.clear();
        for (Block b : waiting) FakeWorld.put(world, b.pos, b.state);
        waiting.clear();
    }

    static boolean busy() {
        return !waiting.isEmpty() || !falling.isEmpty();
    }

    static void clear() {
        waiting.clear();
        falling.clear();
    }
}
