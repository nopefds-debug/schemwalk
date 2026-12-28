package com.example.schemwalk;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads .litematic, .schem and .nbt files into relative position -> block state (air skipped). */
public final class Schematic {
    private static final int MAX = 2_000_000;

    public static Map<BlockPos, BlockState> load(Path file) throws IOException {
        NbtCompound root = NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
        String name = file.getFileName().toString().toLowerCase();
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        if (name.endsWith(".litematic")) litematic(root, out);
        else if (name.endsWith(".schem")) sponge(root, out);
        else structure(root, out);
        if (out.isEmpty()) throw new IOException("no blocks found");
        return out;
    }

    private static BlockState parse(String text) {
        try {
            return BlockArgumentParser.block(Registries.BLOCK, text, false).blockState();
        } catch (CommandSyntaxException e) {
            return Blocks.AIR.getDefaultState(); // unknown or modded block
        }
    }

    private static BlockState[] palette(NbtList list) {
        BlockState[] states = new BlockState[list.size()];
        for (int i = 0; i < states.length; i++) {
            NbtCompound entry = list.getCompoundOrEmpty(i);
            NbtCompound props = entry.getCompoundOrEmpty("Properties");
            StringBuilder s = new StringBuilder(entry.getString("Name", "minecraft:air"));
            if (!props.getKeys().isEmpty()) {
                s.append('[');
                for (String key : props.getKeys()) s.append(key).append('=').append(props.getString(key, "")).append(',');
                s.setCharAt(s.length() - 1, ']');
            }
            states[i] = parse(s.toString());
        }
        return states;
    }

    private static void put(Map<BlockPos, BlockState> out, int x, int y, int z, BlockState state) throws IOException {
        if (state == null || state.isAir()) return;
        out.put(new BlockPos(x, y, z), state);
        if (out.size() > MAX) throw new IOException("schematic is over " + MAX + " blocks");
    }

    private static void sponge(NbtCompound root, Map<BlockPos, BlockState> out) throws IOException {
        NbtCompound s = root.getCompound("Schematic").orElse(root);
        int w = s.getInt("Width", 0), h = s.getInt("Height", 0), l = s.getInt("Length", 0);
        NbtCompound blocks = s.getCompound("Blocks").orElse(null); // version 3
        NbtCompound pal = blocks != null ? blocks.getCompoundOrEmpty("Palette") : s.getCompoundOrEmpty("Palette");
        byte[] data = (blocks != null ? blocks.getByteArray("Data") : s.getByteArray("BlockData"))
                .orElseThrow(() -> new IOException("no block data"));
        Map<Integer, BlockState> states = new java.util.HashMap<>();
        for (String key : pal.getKeys()) states.put(pal.getInt(key, 0), parse(key));
        int i = 0;
        for (int index = 0; i < data.length && index < (long) w * h * l; index++) {
            int value = 0, shift = 0;
            byte b;
            do {
                b = data[i++];
                value |= (b & 127) << shift;
                shift += 7;
            } while ((b & 128) != 0 && i < data.length);
            put(out, index % w, index / (w * l), (index / w) % l, states.get(value));
        }
    }

    private static void litematic(NbtCompound root, Map<BlockPos, BlockState> out) throws IOException {
        NbtCompound regions = root.getCompoundOrEmpty("Regions");
        for (String name : regions.getKeys()) {
            NbtCompound r = regions.getCompoundOrEmpty(name);
            NbtCompound size = r.getCompoundOrEmpty("Size"), pos = r.getCompoundOrEmpty("Position");
            int sx = size.getInt("x", 0), sy = size.getInt("y", 0), sz = size.getInt("z", 0);
            int w = Math.abs(sx), h = Math.abs(sy), l = Math.abs(sz);
            int ox = pos.getInt("x", 0) + (sx < 0 ? sx + 1 : 0);
            int oy = pos.getInt("y", 0) + (sy < 0 ? sy + 1 : 0);
            int oz = pos.getInt("z", 0) + (sz < 0 ? sz + 1 : 0);
            BlockState[] states = palette(r.getListOrEmpty("BlockStatePalette"));
            long[] data = r.getLongArray("BlockStates").orElseThrow(() -> new IOException("no block data"));
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(states.length - 1));
            long mask = (1L << bits) - 1;
            for (long index = 0; index < (long) w * h * l; index++) {
                long bit = index * bits;
                int word = (int) (bit >>> 6), off = (int) (bit & 63);
                long value = data[word] >>> off;
                if (off + bits > 64) value |= data[word + 1] << (64 - off);
                int id = (int) (value & mask);
                if (id >= states.length) continue;
                put(out, ox + (int) (index % w), oy + (int) (index / ((long) w * l)), oz + (int) ((index / w) % l), states[id]);
            }
        }
    }

    private static void structure(NbtCompound root, Map<BlockPos, BlockState> out) throws IOException {
        BlockState[] states = palette(root.getListOrEmpty("palette"));
        NbtList blocks = root.getListOrEmpty("blocks");
        for (int i = 0; i < blocks.size(); i++) {
            NbtCompound b = blocks.getCompoundOrEmpty(i);
            NbtList p = b.getListOrEmpty("pos");
            int id = b.getInt("state", 0);
            if (id >= 0 && id < states.length) put(out, p.getInt(0, 0), p.getInt(1, 0), p.getInt(2, 0), states[id]);
        }
    }
}
