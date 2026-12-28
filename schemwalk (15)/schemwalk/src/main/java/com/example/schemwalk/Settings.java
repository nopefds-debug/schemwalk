package com.example.schemwalk;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** The Visual tab switches, saved to config/lc.properties. */
public final class Settings {
    public static final String[] NAMES = {"Money leg", "Headless", "Puddle Land", "Two droppers"};
    private static final boolean[] on = new boolean[NAMES.length];
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("lc.properties");

    public static boolean moneyLeg() { return on[0]; }
    public static boolean headless() { return on[1]; }
    static boolean puddle() { return on[2]; }
    static boolean droppers() { return on[3]; }
    static boolean get(int i) { return on[i]; }

    static void toggle(int i) {
        on[i] = !on[i];
        Properties p = new Properties();
        for (int k = 0; k < NAMES.length; k++) p.setProperty(NAMES[k], Boolean.toString(on[k]));
        try (Writer w = Files.newBufferedWriter(FILE)) {
            p.store(w, "LC");
        } catch (IOException ignored) {
            // the switches still work, they just won't be remembered
        }
    }

    static void load() {
        if (!Files.exists(FILE)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(FILE)) {
            p.load(r);
            for (int k = 0; k < NAMES.length; k++) on[k] = Boolean.parseBoolean(p.getProperty(NAMES[k]));
        } catch (IOException ignored) {
            // start with everything off
        }
    }
}
