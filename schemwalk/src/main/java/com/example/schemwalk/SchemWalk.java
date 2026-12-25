package com.example.schemwalk;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class SchemWalk implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("schemwalk", "keys"));
        KeyBinding menu = key("menu", GLFW.GLFW_KEY_K, category);
        KeyBinding walk = key("walk", GLFW.GLFW_KEY_J, category);
        KeyBinding fly = key("fly", GLFW.GLFW_KEY_V, category);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.wasPressed()) client.setScreen(new MenuScreen());
            while (walk.wasPressed()) Walker.toggle(client);
            while (fly.wasPressed()) if (Walker.active) Walker.flying = !Walker.flying;
            Walker.tick(client);
        });

        // Fake hotbar, drawn above the real one. Scroll or 1-9 picks the slot.
        HudElementRegistry.addLast(Identifier.of("schemwalk", "hotbar"), (context, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (!Walker.active || mc.player == null) return;
            int left = context.getScaledWindowWidth() / 2 - 90;
            int top = context.getScaledWindowHeight() - 76;
            int selected = mc.player.getInventory().getSelectedSlot();
            for (int i = 0; i < 9; i++) {
                int x = left + i * 20;
                context.fill(x, top, x + 19, top + 19, i == selected ? 0xC0FFFFFF : 0x80000000);
                context.drawItem(Walker.hotbar[i], x + 1, top + 1);
                context.drawStackOverlay(mc.textRenderer, Walker.hotbar[i], x + 1, top + 1);
            }
        });
    }

    private static KeyBinding key(String name, int code, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.schemwalk." + name, InputUtil.Type.KEYSYM, code, category));
    }
}
