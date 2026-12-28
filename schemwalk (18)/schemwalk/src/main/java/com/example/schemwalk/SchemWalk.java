package com.example.schemwalk;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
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
        Maps.load();
        ClientSendMessageEvents.ALLOW_COMMAND.register(EnderChest::command);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer<?>) {
                @SuppressWarnings("unchecked")
                var player = (FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel>) (Object) renderer;
                helper.register(new MoneyLeg(player));
            }
        });
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("schemwalk", "keys"));
        KeyBinding menu = key("menu", GLFW.GLFW_KEY_K, category);
        KeyBinding walk = key("walk", GLFW.GLFW_KEY_J, category);
        KeyBinding maps = key("maps", GLFW.GLFW_KEY_R, category);
        KeyBinding fly = key("fly", GLFW.GLFW_KEY_V, category);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (maps.wasPressed()) {
                if (client.isCtrlPressed() && client.player != null) client.setScreen(new MapScreen());
            }
            while (menu.wasPressed()) client.setScreen(new MenuScreen());
            while (walk.wasPressed()) Walker.toggle(client);
            while (fly.wasPressed()) if (Walker.active) Walker.flying = !Walker.flying;
            Walker.tick(client);
            EnderChest.tick(client);
            Puddle.tick(client);
        });
    }

    private static KeyBinding key(String name, int code, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.schemwalk." + name, InputUtil.Type.KEYSYM, code, category));
    }
}
