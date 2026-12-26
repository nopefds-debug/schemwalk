package com.example.schemwalk;

import com.example.schemwalk.mixin.FallingBlockInvoker;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Drops the build out of the sky, bottom layer first. */
final class Builder {
    private static final int DURATION = 500; // ticks spent launching blocks (about 25 seconds)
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
    private static int perTick, nextId = -2_000_000;

    static void start(Map<BlockPos, BlockState> build) {
        waiting.clear();
        falling.clear();
        build.entrySet().stream()
                .map(e -> new Block(e.getKey(), e.getValue()))
                .sorted(Comparator.<Block>comparingInt(b -> b.pos.getY())
                        .thenComparingInt(b -> b.pos.getX() + b.pos.getZ()))
                .forEach(waiting::add);
        perTick = Math.max(1, (waiting.size() + DURATION - 1) / DURATION);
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
            double drop = 0.04 * group.age * group.age; // speeds up as it falls
            if (drop >= HEIGHT) {
                land(world, group);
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
        Walker.sound(first.pos, first.state.getSoundGroup().getPlaceSound());
        world.addBlockBreakParticles(first.pos, first.state);
    }

    /** Places everything that is still in the air, used when walk mode is turned off early. */
    static void finish(ClientWorld world) {
        for (Falling group : falling) land(world, group);
        falling.clear();
        for (Block b : waiting) FakeWorld.put(world, b.pos, b.state);
        waiting.clear();
    }

    static void clear() {
        waiting.clear();
        falling.clear();
    }
}
