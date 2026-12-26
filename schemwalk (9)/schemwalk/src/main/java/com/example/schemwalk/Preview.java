package com.example.schemwalk;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Paints an angled 3D picture of a schematic into a texture, using each block's map colour. */
final class Preview {
    static final int SIZE = 256;
    static final Identifier ID = Identifier.of("schemwalk", "preview");

    private record Cube(int x, int y, int z, int color) {}

    static void make(MinecraftClient mc, Map<BlockPos, BlockState> build, int turns) {
        Set<BlockPos> solid = new HashSet<>();
        List<Cube> cubes = new ArrayList<>(build.size());
        for (var e : build.entrySet()) {
            BlockPos p = turn(e.getKey(), turns);
            int color = e.getValue().getMapColor(mc.world, BlockPos.ORIGIN).color;
            if (color == 0) color = 0xA8D8F0; // glass and other see-through blocks
            solid.add(p);
            cubes.add(new Cube(p.getX(), p.getY(), p.getZ(), color));
        }
        // only cubes with a face toward the viewer need drawing, back to front
        cubes.removeIf(c -> solid.contains(new BlockPos(c.x + 1, c.y, c.z))
                && solid.contains(new BlockPos(c.x, c.y + 1, c.z))
                && solid.contains(new BlockPos(c.x, c.y, c.z + 1)));
        cubes.sort(Comparator.comparingInt(c -> c.x + c.y + c.z));

        double minX = 1e9, minY = 1e9, maxX = -1e9, maxY = -1e9;
        for (Cube c : cubes) {
            double px = (c.x - c.z) * 0.866, py = (c.x + c.z) * 0.5 - c.y;
            minX = Math.min(minX, px - 0.866); maxX = Math.max(maxX, px + 0.866);
            minY = Math.min(minY, py - 1); maxY = Math.max(maxY, py + 1);
        }
        double s = Math.min(24, (SIZE - 8) / Math.max(maxX - minX, maxY - minY));
        double cx = SIZE / 2.0 - (minX + maxX) / 2 * s, cy = SIZE / 2.0 - (minY + maxY) / 2 * s;

        NativeImage image = new NativeImage(SIZE, SIZE, true);
        for (Cube c : cubes) {
            double x = cx + (c.x - c.z) * 0.866 * s, y = cy + ((c.x + c.z) * 0.5 - c.y) * s;
            double w = 0.866 * s, h = 0.5 * s;
            quad(image, shade(c.color, 1.0), x, y - s, x + w, y - h, x, y, x - w, y - h);
            quad(image, shade(c.color, 0.78), x - w, y - h, x, y, x, y + s, x - w, y + h);
            quad(image, shade(c.color, 0.6), x, y, x + w, y - h, x + w, y + h, x, y + s);
        }
        mc.getTextureManager().registerTexture(ID, new NativeImageBackedTexture(() -> "schemwalk preview", image));
    }

    private static BlockPos turn(BlockPos p, int turns) {
        for (int i = 0; i < (turns & 3); i++) p = new BlockPos(-p.getZ(), p.getY(), p.getX());
        return p;
    }

    private static int shade(int rgb, double k) {
        return 0xFF000000 | (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    /** Fills a convex four-sided shape, given as x,y pairs. */
    private static void quad(NativeImage image, int color, double... v) {
        double top = Math.min(Math.min(v[1], v[3]), Math.min(v[5], v[7]));
        double bottom = Math.max(Math.max(v[1], v[3]), Math.max(v[5], v[7]));
        for (int y = Math.max(0, (int) top); y <= Math.min(SIZE - 1, (int) bottom); y++) {
            double mid = y + 0.5, left = 1e9, right = -1e9;
            for (int i = 0; i < 8; i += 2) {
                double x1 = v[i], y1 = v[i + 1], x2 = v[(i + 2) % 8], y2 = v[(i + 3) % 8];
                if (y1 == y2 || mid < Math.min(y1, y2) || mid > Math.max(y1, y2)) continue;
                double x = x1 + (mid - y1) / (y2 - y1) * (x2 - x1);
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            for (int x = Math.max(0, (int) Math.round(left)); x < Math.min(SIZE, Math.round(right) + 1); x++) {
                image.setColorArgb(x, y, color);
            }
        }
    }
}
