package com.example.schemwalk;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.MapIdComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.map.MapState;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Your three saved maparts: the picture itself is stored, so it works on any server or world. */
final class Maps {
    static final String[] SPOTS = {"Left dropper", "Lodestone", "Right dropper"};
    private static final byte[][] saved = new byte[3][];
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("lc_maps");
    private static int nextId = 2_000_000_000; // far above any real map id

    static void load() {
        for (int i = 0; i < 3; i++) {
            try {
                Path f = DIR.resolve(i + ".bin");
                if (Files.exists(f)) {
                    byte[] data = Files.readAllBytes(f);
                    if (data.length == 128 * 128) saved[i] = data;
                }
            } catch (IOException ignored) {
                // that spot just stays empty
            }
        }
    }

    static boolean set(int spot, byte[] colors) {
        saved[spot] = colors == null ? null : colors.clone();
        preview("saved" + spot, saved[spot]);
        try {
            Files.createDirectories(DIR);
            if (saved[spot] == null) Files.deleteIfExists(DIR.resolve(spot + ".bin"));
            else Files.write(DIR.resolve(spot + ".bin"), saved[spot]);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    static byte[] get(int spot) {
        return saved[spot];
    }

    /** The picture of a real map item, or null if the server hasn't sent it yet. */
    static byte[] colors(ClientWorld world, ItemStack stack) {
        MapIdComponent id = stack.get(DataComponentTypes.MAP_ID);
        if (id == null) return null;
        MapState state = world.getMapState(id);
        return state == null ? null : state.colors.clone();
    }

    /** A ghost map item showing the saved picture, or an empty stack. */
    static ItemStack item(ClientWorld world, int spot) {
        if (saved[spot] == null) return ItemStack.EMPTY;
        MapIdComponent id = new MapIdComponent(nextId++);
        MapState state = MapState.of((byte) 0, true, World.OVERWORLD);
        System.arraycopy(saved[spot], 0, state.colors, 0, 128 * 128);
        world.putClientsideMapState(id, state);
        ItemStack stack = new ItemStack(Items.FILLED_MAP);
        stack.set(DataComponentTypes.MAP_ID, id);
        return stack;
    }

    static Identifier texture(String name) {
        return Identifier.of("schemwalk", "map_" + name);
    }

    /** Makes a little picture of the map for the picker screen. */
    static void preview(String name, byte[] colors) {
        NativeImage image = new NativeImage(128, 128, true);
        if (colors != null) {
            for (int y = 0; y < 128; y++) {
                for (int x = 0; x < 128; x++) {
                    image.setColorArgb(x, y, MapColor.getRenderColor(colors[x + y * 128] & 255));
                }
            }
        }
        MinecraftClient.getInstance().getTextureManager()
                .registerTexture(texture(name), new NativeImageBackedTexture(() -> "lc map", image));
    }
}
