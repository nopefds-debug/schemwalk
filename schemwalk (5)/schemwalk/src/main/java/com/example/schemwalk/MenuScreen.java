package com.example.schemwalk;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class MenuScreen extends Screen {
    private final List<Path> files = new ArrayList<>();
    private int page;
    private String status = "";

    public MenuScreen() {
        super(Text.literal("Pick a schematic"));
    }

    @Override
    protected void init() {
        files.clear();
        Path game = client.runDirectory.toPath();
        for (Path dir : new Path[]{game.resolve("schematics"), game.resolve("config/worldedit/schematics")}) {
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.filter(p -> p.toString().toLowerCase().matches(".*\\.(litematic|schem|nbt)")).sorted().forEach(files::add);
            } catch (IOException e) {
                status = "Could not read " + dir;
            }
        }
        if (files.isEmpty()) status = "No .litematic, .schem or .nbt files in " + game.resolve("schematics");

        int rows = Math.max(1, (height - 90) / 22);
        int pages = Math.max(1, (files.size() + rows - 1) / rows);
        page = Math.floorMod(page, pages);
        for (int i = page * rows; i < Math.min(files.size(), (page + 1) * rows); i++) {
            Path file = files.get(i);
            addDrawableChild(ButtonWidget.builder(Text.literal(file.getFileName().toString()), b -> build(file))
                    .dimensions(width / 2 - 120, 40 + (i - page * rows) * 22, 240, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("< Prev"), b -> { page--; clearAndInit(); })
                .dimensions(width / 2 - 120, height - 30, 76, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Remove build"), b -> { Walker.stop(client); FakeWorld.clear(client.world); close(); })
                .dimensions(width / 2 - 40, height - 30, 80, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Next >"), b -> { page++; clearAndInit(); })
                .dimensions(width / 2 + 44, height - 30, 76, 20).build());
    }

    /** Places the build a few blocks in front of you, its floor level with your feet. */
    private void build(Path file) {
        try {
            Map<BlockPos, BlockState> raw = Schematic.load(file);
            int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE;
            int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
            for (BlockPos p : raw.keySet()) {
                x0 = Math.min(x0, p.getX()); x1 = Math.max(x1, p.getX());
                y0 = Math.min(y0, p.getY()); y1 = Math.max(y1, p.getY());
                z0 = Math.min(z0, p.getZ()); z1 = Math.max(z1, p.getZ());
            }
            BlockPos at = client.player.getBlockPos();
            Direction face = client.player.getHorizontalFacing();
            int dx = at.getX() - (x0 + x1) / 2, dz = at.getZ() - (z0 + z1) / 2;
            if (face == Direction.EAST) dx = at.getX() + 3 - x0;
            if (face == Direction.WEST) dx = at.getX() - 3 - x1;
            if (face == Direction.SOUTH) dz = at.getZ() + 3 - z0;
            if (face == Direction.NORTH) dz = at.getZ() - 3 - z1;
            Map<BlockPos, BlockState> moved = new HashMap<>();
            for (var e : raw.entrySet()) moved.put(e.getKey().add(dx, at.getY() - y0, dz), e.getValue());
            // dig out the space: everything around the build that isn't part of it becomes fake air
            long volume = (x1 - x0 + 5L) * (y1 - y0 + 3L) * (z1 - z0 + 5L);
            if (volume > 3_000_000) throw new IOException("too big to dig out");
            for (BlockPos p : BlockPos.iterate(x0 + dx - 2, at.getY(), z0 + dz - 2, x1 + dx + 2, at.getY() + y1 - y0 + 2, z1 + dz + 2)) {
                moved.putIfAbsent(p.toImmutable(), Blocks.AIR.getDefaultState());
            }
            Walker.stop(client);
            FakeWorld.set(client.world, moved);
            Walker.start(client);
            close();
        } catch (Exception e) {
            status = "Failed: " + e.getMessage();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(status), width / 2, 27, 0xFFFF7777);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
