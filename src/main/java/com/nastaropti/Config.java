package com.nastaropti;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Config {
    public static boolean fastCrystal = false;
    public static boolean crystalOptimizer = false;
    public static boolean dtapOptimizer = false;
    public static boolean fastExp = false;
    public static boolean chestEsp = false;
    public static int placeDelay = 0; // ticks, vanilla = 4
    public static int hitDelay = 0;   // ticks, vanilla = 10

    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("nastaropti.properties");
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
            fastCrystal = Boolean.parseBoolean(p.getProperty("fastCrystal", "false"));
            crystalOptimizer = Boolean.parseBoolean(p.getProperty("crystalOptimizer", "false"));
            dtapOptimizer = Boolean.parseBoolean(p.getProperty("dtapOptimizer", "false"));
            fastExp = Boolean.parseBoolean(p.getProperty("fastExp", "false"));
            chestEsp = Boolean.parseBoolean(p.getProperty("chestEsp", "false"));
            placeDelay = clamp(parse(p.getProperty("placeDelay"), 0), 0, 4);
            hitDelay = clamp(parse(p.getProperty("hitDelay"), 0), 0, 10);
        } catch (IOException ignored) {
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("fastCrystal", Boolean.toString(fastCrystal));
        p.setProperty("crystalOptimizer", Boolean.toString(crystalOptimizer));
        p.setProperty("dtapOptimizer", Boolean.toString(dtapOptimizer));
        p.setProperty("fastExp", Boolean.toString(fastExp));
        p.setProperty("chestEsp", Boolean.toString(chestEsp));
        p.setProperty("placeDelay", Integer.toString(placeDelay));
        p.setProperty("hitDelay", Integer.toString(hitDelay));
        try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "Nastaropti");
        } catch (IOException ignored) {
        }
    }

    private static int parse(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return def;
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
