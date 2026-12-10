package com.nastaropti;

import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Config {
    public static boolean fastCrystal = false;
    public static boolean fastExp = false;
    public static boolean chestEsp = false;
    public static boolean mouseTweaks = true; // bundled Mouse Tweaks on/off
    public static int placeDelay = 0; // ticks, vanilla = 4
    public static int hitDelay = 0;   // ticks, vanilla = 10

    // Hub key: fixed (not rebindable, not listed in Controls).
    public static final int HUB_KEY = GLFW.GLFW_KEY_F9;

    // Keys are stored as: -1 = unbound, 0..999 = GLFW keyboard key, 1000+n = mouse button n.
    public static final int MOUSE_BASE = 1000;
    public static int freecamKey = GLFW.GLFW_KEY_H;
    public static int zoomKey = GLFW.GLFW_KEY_C;

    // Optional toggle keys for the features (-1 = unbound). Press once = ON, press again = OFF.
    public static int fastCrystalKey = -1;
    public static int fastExpKey = -1;
    public static int chestEspKey = -1;
    public static int mouseTweaksKey = -1;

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
            fastExp = Boolean.parseBoolean(p.getProperty("fastExp", "false"));
            chestEsp = Boolean.parseBoolean(p.getProperty("chestEsp", "false"));
            mouseTweaks = Boolean.parseBoolean(p.getProperty("mouseTweaks", "true"));
            placeDelay = clamp(parse(p.getProperty("placeDelay"), 0), 0, 4);
            hitDelay = clamp(parse(p.getProperty("hitDelay"), 0), 0, 10);
            freecamKey = parse(p.getProperty("freecamKey"), GLFW.GLFW_KEY_H);
            zoomKey = parse(p.getProperty("zoomKey"), GLFW.GLFW_KEY_C);
            fastCrystalKey = parse(p.getProperty("fastCrystalKey"), -1);
            fastExpKey = parse(p.getProperty("fastExpKey"), -1);
            chestEspKey = parse(p.getProperty("chestEspKey"), -1);
            mouseTweaksKey = parse(p.getProperty("mouseTweaksKey"), -1);
        } catch (IOException ignored) {
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("fastCrystal", Boolean.toString(fastCrystal));
        p.setProperty("fastExp", Boolean.toString(fastExp));
        p.setProperty("chestEsp", Boolean.toString(chestEsp));
        p.setProperty("mouseTweaks", Boolean.toString(mouseTweaks));
        p.setProperty("placeDelay", Integer.toString(placeDelay));
        p.setProperty("hitDelay", Integer.toString(hitDelay));
        p.setProperty("freecamKey", Integer.toString(freecamKey));
        p.setProperty("zoomKey", Integer.toString(zoomKey));
        p.setProperty("fastCrystalKey", Integer.toString(fastCrystalKey));
        p.setProperty("fastExpKey", Integer.toString(fastExpKey));
        p.setProperty("chestEspKey", Integer.toString(chestEspKey));
        p.setProperty("mouseTweaksKey", Integer.toString(mouseTweaksKey));
        try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "Nastaropti");
        } catch (IOException ignored) {
        }
    }

    /** Display name of a stored key code. Uses only GLFW so it does not depend on Minecraft's input classes. */
    public static String keyName(int code) {
        if (code < 0) return "None";
        if (code >= MOUSE_BASE) {
            int b = code - MOUSE_BASE;
            return switch (b) {
                case 0 -> "Left Click";
                case 1 -> "Right Click";
                case 2 -> "Middle Click";
                default -> "Mouse " + (b + 1);
            };
        }
        if (code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F25) return "F" + (code - GLFW.GLFW_KEY_F1 + 1);
        if (code >= GLFW.GLFW_KEY_KP_0 && code <= GLFW.GLFW_KEY_KP_9) return "Keypad " + (code - GLFW.GLFW_KEY_KP_0);
        switch (code) {
            case GLFW.GLFW_KEY_SPACE: return "Space";
            case GLFW.GLFW_KEY_ENTER: return "Enter";
            case GLFW.GLFW_KEY_TAB: return "Tab";
            case GLFW.GLFW_KEY_INSERT: return "Insert";
            case GLFW.GLFW_KEY_HOME: return "Home";
            case GLFW.GLFW_KEY_END: return "End";
            case GLFW.GLFW_KEY_PAGE_UP: return "Page Up";
            case GLFW.GLFW_KEY_PAGE_DOWN: return "Page Down";
            case GLFW.GLFW_KEY_UP: return "Up";
            case GLFW.GLFW_KEY_DOWN: return "Down";
            case GLFW.GLFW_KEY_LEFT: return "Left";
            case GLFW.GLFW_KEY_RIGHT: return "Right";
            case GLFW.GLFW_KEY_LEFT_SHIFT: return "Left Shift";
            case GLFW.GLFW_KEY_RIGHT_SHIFT: return "Right Shift";
            case GLFW.GLFW_KEY_LEFT_CONTROL: return "Left Ctrl";
            case GLFW.GLFW_KEY_RIGHT_CONTROL: return "Right Ctrl";
            case GLFW.GLFW_KEY_LEFT_ALT: return "Left Alt";
            case GLFW.GLFW_KEY_RIGHT_ALT: return "Right Alt";
            case GLFW.GLFW_KEY_CAPS_LOCK: return "Caps Lock";
            case GLFW.GLFW_KEY_PRINT_SCREEN: return "Print Screen";
            case GLFW.GLFW_KEY_SCROLL_LOCK: return "Scroll Lock";
            case GLFW.GLFW_KEY_PAUSE: return "Pause";
            case GLFW.GLFW_KEY_NUM_LOCK: return "Num Lock";
            default: break;
        }
        try {
            String n = GLFW.glfwGetKeyName(code, 0);
            if (n != null && !n.isEmpty()) return n.toUpperCase();
        } catch (Throwable ignored) {
        }
        return "Key " + code;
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
