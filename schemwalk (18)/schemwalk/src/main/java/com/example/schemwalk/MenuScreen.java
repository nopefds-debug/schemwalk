package com.example.schemwalk;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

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
    private static final String[] TABS = {"Fake Build", "Visual"};
    private static int tab;
    private final float[] slide = new float[Settings.NAMES.length];
    private long lastFrame;
    private String status = "", info = "Pick a schematic";

    public MenuScreen() {
        super(Text.literal("LC"));
    }

    @Override
    protected void init() {
        files.clear();
        for (int i = 0; i < slide.length; i++) slide[i] = Settings.get(i) ? 1 : 0;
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
        context.drawTextWithShadow(textRenderer, title, x + 14, y + 9, 0xFF8FE3FF);
        for (int i = 0; i < TABS.length; i++) {
            boolean lit = tab == i || inside(mouseX, mouseY, tabX(i), y + 5, 80, 16);
            bubble(context, tabX(i), y + 5, 80, 16, 8, lit);
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(TABS[i]), tabX(i) + 40, y + 9,
                    tab == i ? 0xFFFFFFFF : 0xFFA0B0C0);
        }
        if (tab == 1) {
            visual(context, mouseX, mouseY);
            return;
        }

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
        for (int i = 0; i < TABS.length; i++) {
            if (inside(mx, my, tabX(i), py() + 5, 80, 16)) {
                if (tab != i) sound(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.3f);
                tab = i;
                return true;
            }
        }
        if (tab == 1) {
            for (int i = 0; i < Settings.NAMES.length; i++) {
                if (!inside(mx, my, px() + 12, switchY(i), pw() - 24, 28)) continue;
                Settings.toggle(i);
                sound(Settings.get(i) ? SoundEvents.BLOCK_COPPER_BULB_TURN_ON : SoundEvents.BLOCK_COPPER_BULB_TURN_OFF, 1.2f);
                return true;
            }
            return super.mouseClicked(click, doubled);
        }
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
        if (tab != 0) return false;
        scroll = Math.max(0, Math.min(files.size() - rows(), scroll - (int) Math.signum(vertical)));
        return true;
    }

    private int tabX(int i) { return px() + 40 + i * 86; }
    private int switchY(int i) { return py() + 32 + i * 34; }

    private void sound(SoundEvent sound, float pitch) {
        // played right at the camera, which is the pretend body while walking
        Vec3d at = Walker.active ? Walker.eye(1f) : client.player.getEyePos();
        client.world.playSoundClient(at.x, at.y, at.z, sound, SoundCategory.PLAYERS, 0.8f, pitch, false);
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int from = a >>> shift & 255, to = b >>> shift & 255;
            out |= (int) (from + (to - from) * t) << shift;
        }
        return out;
    }

    private void visual(DrawContext context, int mouseX, int mouseY) {
        long now = System.nanoTime();
        float step = lastFrame == 0 ? 0 : Math.min(1f, (now - lastFrame) / 1e9f * 14f);
        lastFrame = now;
        for (int i = 0; i < Settings.NAMES.length; i++) {
            int y = switchY(i);
            bubble(context, px() + 12, y, pw() - 24, 28, 12, inside(mouseX, mouseY, px() + 12, y, pw() - 24, 28));
            context.drawTextWithShadow(textRenderer, Text.literal(Settings.NAMES[i]), px() + 24, y + 10, 0xFFFFFFFF);
            slide[i] += ((Settings.get(i) ? 1 : 0) - slide[i]) * step; // the knob glides over
            int sx = px() + pw() - 62;
            round(context, sx, y + 6, 36, 16, 8, mix(0xFF4A5366, 0xFF35D0A0, slide[i]));
            round(context, sx + 2 + Math.round(20 * slide[i]), y + 8, 12, 12, 6, 0xFFFFFFFF);
        }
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
            Walker.spawnAt(middle(solid, (x0 + x1) / 2 + dx, at.getY(), (z0 + z1) / 2 + dz,
                    at.getY() + y1 - y0, Math.max(x1 - x0, z1 - z0) / 2 + 1));
            close();
        } catch (Exception e) {
            status = "Failed: " + e.getMessage();
        }
    }

    /** The standing spot closest to the centre of the build, on its lowest floor. */
    private static Vec3d middle(Map<BlockPos, BlockState> solid, int cx, int base, int cz, int top, int reach) {
        for (int r = 0; r <= reach; r++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != r) continue; // only the edge of this ring
                    for (int y = base; y <= top + 1; y++) {
                        BlockPos feet = new BlockPos(cx + x, y, cz + z);
                        boolean floor = y == base || solid.containsKey(feet.down());
                        if (floor && !solid.containsKey(feet) && !solid.containsKey(feet.up())) {
                            return new Vec3d(cx + x + 0.5, y, cz + z + 0.5);
                        }
                    }
                }
            }
        }
        return new Vec3d(cx + 0.5, top + 1, cz + 0.5);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
