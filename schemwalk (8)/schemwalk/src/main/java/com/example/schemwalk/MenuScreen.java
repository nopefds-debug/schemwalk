package com.example.schemwalk;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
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

/** Rounded, see-through schematic picker with a preview. */
public class MenuScreen extends Screen {
    private static final int ROW = 20;
    private final List<Path> files = new ArrayList<>();
    private Path selected;
    private Map<BlockPos, BlockState> raw;
    private int scroll, turns;
    private String status = "", info = "Pick a schematic";

    public MenuScreen() {
        super(Text.literal("Schematics"));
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
        if (files.isEmpty()) status = "No schematics in your schematics folder";
    }

    // panel layout
    private int pw() { return Math.min(400, width - 16); }
    private int ph() { return Math.min(240, height - 16); }
    private int px() { return (width - pw()) / 2; }
    private int py() { return (height - ph()) / 2; }
    private int listWidth() { return pw() * 2 / 5; }
    private int rows() { return Math.max(1, (ph() - 64) / ROW); }
    private int previewX() { return px() + listWidth() + 16; }
    private int previewWidth() { return pw() - listWidth() - 24; }
    private int previewHeight() { return ph() - 76; }
    private int buttonWidth() { return (pw() - 32) / 3; }
    private int buttonX(int i) { return px() + 8 + i * (buttonWidth() + 8); }
    private int buttonY() { return py() + ph() - 28; }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - d * d));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        c.fill(x, y + r, x + w, y + h - r, color);
    }

    private void bubble(DrawContext c, int x, int y, int w, int h, int r, boolean lit) {
        round(c, x, y, w, h, r, lit ? 0x70BFE8FF : 0x40BFE8FF);           // rim
        round(c, x + 1, y + 1, w - 2, h - 2, r - 1, 0x60101828);          // glass
        c.fill(x + r, y + 2, x + w - r, y + 3, 0x50FFFFFF);               // shine
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // nothing: no blur or darkening, so the world shows through
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int x = px(), y = py();
        bubble(context, x, y, pw(), ph(), 14, false);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, y + 9, 0xFFFFFFFF);

        for (int i = 0; i < rows() && scroll + i < files.size(); i++) {
            Path file = files.get(scroll + i);
            int ry = y + 26 + i * ROW;
            boolean lit = file.equals(selected) || inside(mouseX, mouseY, x + 8, ry, listWidth(), ROW - 2);
            bubble(context, x + 8, ry, listWidth(), ROW - 2, 8, lit);
            String name = textRenderer.trimToWidth(file.getFileName().toString(), listWidth() - 14);
            context.drawTextWithShadow(textRenderer, Text.literal(name), x + 15, ry + 5, lit ? 0xFFFFFFFF : 0xFFC8D8E8);
        }

        int bx = previewX(), by = y + 26, bw = previewWidth(), bh = previewHeight();
        bubble(context, bx, by, bw, bh, 12, false);
        if (raw != null) {
            int side = Math.min(bw, bh) - 8;
            context.drawTexture(RenderPipelines.GUI_TEXTURED, Preview.ID, bx + (bw - side) / 2, by + (bh - side) / 2,
                    0f, 0f, side, side, Preview.SIZE, Preview.SIZE, Preview.SIZE, Preview.SIZE);
        }
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(status.isEmpty() ? info : status),
                bx + bw / 2, by + bh + 4, status.isEmpty() ? 0xFFC8D8E8 : 0xFFFF7777);

        String[] labels = {"Build", "Remove build", "Close"};
        for (int i = 0; i < 3; i++) {
            boolean lit = inside(mouseX, mouseY, buttonX(i), buttonY(), buttonWidth(), 20);
            bubble(context, buttonX(i), buttonY(), buttonWidth(), 20, 10, lit);
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(labels[i]), buttonX(i) + buttonWidth() / 2,
                    buttonY() + 6, i == 0 && raw == null ? 0xFF808890 : 0xFFFFFFFF);
        }
    }

    private void click() {
        ClickableWidget.playClickSound(client.getSoundManager());
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (int i = 0; i < rows() && scroll + i < files.size(); i++) {
            if (inside(mx, my, px() + 8, py() + 26 + i * ROW, listWidth(), ROW - 2)) {
                click();
                select(files.get(scroll + i));
                return true;
            }
        }
        if (raw != null && inside(mx, my, previewX(), py() + 26, previewWidth(), previewHeight())) {
            click();
            Preview.make(client, raw, ++turns); // click the picture to spin it
            return true;
        }
        for (int i = 0; i < 3; i++) {
            if (!inside(mx, my, buttonX(i), buttonY(), buttonWidth(), 20)) continue;
            click();
            if (i == 0) build();
            if (i == 1) {
                Walker.stop(client);
                FakeWorld.clear(client.world);
                close();
            }
            if (i == 2) close();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(files.size() - rows(), scroll - (int) Math.signum(vertical)));
        return true;
    }

    private void select(Path file) {
        try {
            raw = Schematic.load(file);
            selected = file;
            turns = 0;
            status = "";
            info = raw.size() + " blocks (click picture to spin)";
            Preview.make(client, raw, turns);
        } catch (Exception e) {
            raw = null;
            status = "Failed: " + e.getMessage();
        }
    }

    /** Places the build a few blocks in front of you, its floor level with your feet. */
    private void build() {
        if (raw == null) return;
        try {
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
            // dig the hole first, then let the blocks rain into it
            Map<BlockPos, BlockState> air = new HashMap<>(), solid = new HashMap<>();
            moved.forEach((p, state) -> (state.isAir() ? air : solid).put(p, state));
            Walker.stop(client);
            FakeWorld.set(client.world, air);
            Builder.start(solid);
            Walker.start(client);
            close();
        } catch (Exception e) {
            status = "Failed: " + e.getMessage();
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
