package com.example.schemwalk;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class SchemWalk implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Settings.load();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("schemwalk", "keys"));
        KeyBinding menu = key("menu", GLFW.GLFW_KEY_K, category);
        KeyBinding walk = key("walk", GLFW.GLFW_KEY_J, category);
        KeyBinding fly = key("fly", GLFW.GLFW_KEY_V, category);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.wasPressed()) client.setScreen(new MenuScreen());
            while (walk.wasPressed()) Walker.toggle(client);
            while (fly.wasPressed()) if (Walker.active) Walker.flying = !Walker.flying;
            Walker.tick(client);
            Puddle.tick(client);
        });
    }

    private static KeyBinding key(String name, int code, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.schemwalk." + name, InputUtil.Type.KEYSYM, code, category));
    }
}
