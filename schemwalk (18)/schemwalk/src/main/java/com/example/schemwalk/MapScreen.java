package com.example.schemwalk;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Ctrl+R: choose which mapart goes under each part of the dropper setup. */
public class MapScreen extends Screen {
    private final List<byte[]> maps = new ArrayList<>();
    private int spot;
    private String note = "Pick a spot, then click a map";

    public MapScreen() {
        super(Text.literal("Maparts"));
    }

    @Override
    protected void init() {
        maps.clear();
        var inv = client.player.getInventory();
        for (int i = 0; i < 41 && maps.size() < 16; i++) {
            ItemStack stack = inv.getStack(i);
            byte[] colors = Maps.colors(client.world, stack);
            if (colors == null) continue;
            Maps.preview("inv" + maps.size(), colors);
            maps.add(colors);
        }
        for (int i = 0; i < 3; i++) Maps.preview("saved" + i, Maps.get(i));
        if (maps.isEmpty()) note = "No loaded maps in your inventory";
    }

    private int spotX(int i) { return width / 2 - 116 + i * 80; }
    private int spotY() { return height / 2 - 90; }
    private int mapX(int i) { return width / 2 - 148 + (i % 8) * 37; }
    private int mapY(int i) { return height / 2 + 12 + (i / 8) * 37; }

    private static boolean inside(double mx, double my, int x, int y, int size) {
        return mx >= x && mx < x + size && my >= y && my < y + size;
    }

    private static void picture(DrawContext c, String name, int x, int y, int size) {
        c.drawTexture(RenderPipelines.GUI_TEXTURED, Maps.texture(name), x, y, 0f, 0f, size, size, 128, 128, 128, 128);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(note), width / 2, spotY() - 16, 0xFFFFFFFF);
        for (int i = 0; i < 3; i++) {
            context.fill(spotX(i) - 3, spotY() - 3, spotX(i) + 75, spotY() + 75, i == spot ? 0xFF35D0A0 : 0x80FFFFFF);
            context.fill(spotX(i), spotY(), spotX(i) + 72, spotY() + 72, 0xC0101828);
            picture(context, "saved" + i, spotX(i), spotY(), 72);
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(Maps.SPOTS[i]), spotX(i) + 36, spotY() + 79, 0xFFFFFFFF);
        }
        for (int i = 0; i < maps.size(); i++) {
            if (inside(mouseX, mouseY, mapX(i), mapY(i), 34)) {
                context.fill(mapX(i) - 2, mapY(i) - 2, mapX(i) + 36, mapY(i) + 36, 0xFFFFFFFF);
            }
            picture(context, "inv" + i, mapX(i), mapY(i), 34);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (int i = 0; i < 3; i++) {
            if (inside(click.x(), click.y(), spotX(i), spotY(), 72)) {
                spot = i;
                ClickableWidget.playClickSound(client.getSoundManager());
                return true;
            }
        }
        for (int i = 0; i < maps.size(); i++) {
            if (inside(click.x(), click.y(), mapX(i), mapY(i), 34)) {
                note = Maps.set(spot, maps.get(i)) ? "Saved for " + Maps.SPOTS[spot] : "Could not save the file";
                ClickableWidget.playClickSound(client.getSoundManager());
                if (client.world != null) DropperSetup.remove(client.world); // rebuilt with the new picture
                spot = (spot + 1) % 3;
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
