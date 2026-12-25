package com.example.schemwalk;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/** Looks like the normal dispenser screen, but nothing is sent to the server. */
public class DispenserScreen extends Screen {
    private static final Identifier TEXTURE = Identifier.of("minecraft", "textures/gui/container/dispenser.png");
    private final BlockPos pos;

    public DispenserScreen(BlockPos pos, Text title) {
        super(title);
        this.pos = pos.toImmutable();
    }

    private int left() { return (width - 176) / 2; }
    private int top() { return (height - 166) / 2; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int x = left(), y = top();
        context.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0f, 0f, 176, 166, 256, 256);
        context.drawText(textRenderer, title, x + 8, y + 6, 0xFF404040, false);
        ItemStack[] slots = Gadgets.slots(pos);
        for (int i = 0; i < 9; i++) {
            item(context, slots[i], x + 62 + (i % 3) * 18, y + 17 + (i / 3) * 18, mouseX, mouseY);
            item(context, client.player.getInventory().getStack(i), x + 8 + i * 18, y + 142, mouseX, mouseY);
        }
    }

    private void item(DrawContext context, ItemStack stack, int x, int y, int mouseX, int mouseY) {
        context.drawItem(stack, x, y);
        context.drawStackOverlay(textRenderer, stack, x, y);
        if (over(mouseX, mouseY, x, y)) context.fill(x, y, x + 16, y + 16, 0x60FFFFFF);
    }

    private static boolean over(double mx, double my, int x, int y) {
        return mx >= x && mx < x + 16 && my >= y && my < y + 16;
    }

    /** Click a hotbar stack to put it in; click a dispenser stack to take it out. */
    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!Walker.active) return false;
        ItemStack[] slots = Gadgets.slots(pos);
        for (int i = 0; i < 9; i++) {
            if (over(click.x(), click.y(), left() + 62 + (i % 3) * 18, top() + 17 + (i / 3) * 18)) {
                ItemStack rest = slots[i].copy();
                while (!rest.isEmpty()) {
                    ItemStack one = rest.copy();
                    one.setCount(1);
                    if (!Walker.give(client, one)) break;
                    rest.decrement(1);
                }
                slots[i] = rest.isEmpty() ? ItemStack.EMPTY : rest;
                return true;
            }
            if (over(click.x(), click.y(), left() + 8 + i * 18, top() + 142)) {
                ItemStack held = client.player.getInventory().getStack(i);
                if (held.isEmpty()) return true;
                for (int j = 0; j < 9; j++) {
                    if (slots[j].isEmpty()) {
                        slots[j] = held.copy();
                        Walker.show(client, i, ItemStack.EMPTY);
                        return true;
                    }
                }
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
