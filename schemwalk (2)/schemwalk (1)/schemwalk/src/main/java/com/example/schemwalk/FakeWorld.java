package com.example.schemwalk;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The fake build. Blocks exist only in this client's world, and only while walk mode is on. */
public final class FakeWorld {
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
    private static final int PER_TICK = 8000;

    static final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private static final Map<BlockPos, BlockState> originals = new HashMap<>();
    private static final List<BlockPos> order = new ArrayList<>();
    private static int cursor;

    static void set(ClientWorld world, Map<BlockPos, BlockState> build) {
        clear(world);
        blocks.putAll(build);
        order.addAll(build.keySet());
        order.sort((a, b) -> Integer.compare(a.getY(), b.getY())); // builds from the bottom up
    }

    /** Applies a slice each tick: builds gradually and repairs blocks the server overwrites. */
    static void tick(ClientWorld world) {
        for (int i = 0; i < Math.min(PER_TICK, order.size()); i++) {
            cursor = (cursor + 1) % order.size();
            apply(world, order.get(cursor));
        }
    }

    private static void apply(ClientWorld world, BlockPos pos) {
        BlockState fake = blocks.get(pos);
        if (fake == null || !world.isChunkLoaded(pos)) return;
        BlockState now = world.getBlockState(pos);
        if (now == fake) return;
        if (!originals.containsKey(pos)) {
            if (!now.isReplaceable()) return; // never cover a real solid block
            originals.put(pos, now);
        }
        world.setBlockState(pos, fake, FLAGS);
    }

    static boolean place(ClientWorld world, BlockPos pos, BlockState state) {
        if (!world.getBlockState(pos).isReplaceable()) return false;
        if (!blocks.containsKey(pos)) order.add(pos);
        blocks.put(pos, state);
        apply(world, pos);
        return true;
    }

    /** Changes a block that is already part of the build. */
    static void change(ClientWorld world, BlockPos pos, BlockState state) {
        if (!blocks.containsKey(pos)) return;
        blocks.put(pos.toImmutable(), state);
        apply(world, pos);
    }

    static void remove(ClientWorld world, BlockPos pos) {
        blocks.remove(pos);
        BlockState original = originals.remove(pos);
        if (original != null) world.setBlockState(pos, original, FLAGS);
    }

    /** Takes the fake blocks out of the world but remembers the build. */
    static void hide(ClientWorld world) {
        originals.forEach((pos, state) -> world.setBlockState(pos, state, FLAGS));
        originals.clear();
    }

    static void clear(ClientWorld world) {
        if (world != null) hide(world);
        forget();
    }

    static void forget() {
        blocks.clear();
        originals.clear();
        order.clear();
        cursor = 0;
        Gadgets.clear();
    }
}
