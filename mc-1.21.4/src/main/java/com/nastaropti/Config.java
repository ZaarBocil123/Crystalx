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
    public static boolean fastObsidian = false;
    public static boolean chestEsp = false;
    public static boolean mouseTweaks = true; // bundled Mouse Tweaks on/off
    public static boolean blockEsp = false;
    /** Comma separated keys of the blocks picked in the Block ESP list (see BlockEspList). */
    public static String blockEspSet = "diamond,debris";

    // PVP
    public static boolean triggerbot = false;
    public static boolean triggerPlayersOnly = true;
    public static int triggerCharge = 9;   // minimum attack charge in tenths (0-10 = 0%-100%)
    // weapons the Triggerbot is allowed to hit with (what you hold in your main hand)
    public static boolean triggerSword = true;
    public static boolean triggerAxe = true;
    public static boolean triggerMace = true;
    public static boolean triggerTrident = true;
    public static boolean triggerOther = false; // fists / any other item
    public static boolean hopperTotem = false;
    public static int hopperDelay = 0;     // ticks to wait before a new totem is moved to the offhand (0-10)
    public static boolean autoCrystal = false;
    public static int crystalRange = 4;    // blocks (3-5)
    public static int crystalDelay = 2;    // ticks between actions (0-10)
    public static int crystalMaxSelf = 8;  // max estimated damage to you (2-20, half hearts)
    public static boolean crystalPlace = true;
    public static boolean crystalBreak = true;
    public static boolean hitbox = false;
    public static int hitboxSize = 3;      // extra hitbox size in tenths of a block (1-10)

    // Auto Anchor (anchor macro) settings
    public static boolean autoAnchor = false;
    public static int anchorCharges = 1;   // how many glowstone to put in before exploding (1-4)
    public static int anchorDelay = 1;     // ticks between each macro step (0-10)
    public static int anchorGlowSlot = 0;  // hotbar slot of glowstone, 0 = auto find
    public static int anchorBoomSlot = 0;  // hotbar slot used to explode, 0 = auto (totem / any non glowstone)
    public static boolean anchorSwapBack = true; // go back to the slot you were holding
    public static int placeDelay = 0; // ticks, vanilla = 4
    public static int hitDelay = 0;   // ticks, vanilla = 10

    // Hub key: fixed (not rebindable, not listed in Controls).
    public static final int HUB_KEY = GLFW.GLFW_KEY_F9;

    // Keys are stored as: -1 = unbound, 0..999 = GLFW keyboard key, 1000+n = mouse button n.
    public static final int MOUSE_BASE = 1000;
    public static int freecamKey = GLFW.GLFW_KEY_H;
    public static int zoomKey = GLFW.GLFW_KEY_C;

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
            fastObsidian = Boolean.parseBoolean(p.getProperty("fastObsidian", "false"));
            chestEsp = Boolean.parseBoolean(p.getProperty("chestEsp", "false"));
            mouseTweaks = Boolean.parseBoolean(p.getProperty("mouseTweaks", "true"));
            blockEsp = Boolean.parseBoolean(p.getProperty("blockEsp", "false"));
            blockEspSet = p.getProperty("blockEspSet", "diamond,debris");
            triggerbot = Boolean.parseBoolean(p.getProperty("triggerbot", "false"));
            triggerPlayersOnly = Boolean.parseBoolean(p.getProperty("triggerPlayersOnly", "true"));
            triggerCharge = clamp(parse(p.getProperty("triggerCharge"), 9), 0, 10);
            triggerSword = Boolean.parseBoolean(p.getProperty("triggerSword", "true"));
            triggerAxe = Boolean.parseBoolean(p.getProperty("triggerAxe", "true"));
            triggerMace = Boolean.parseBoolean(p.getProperty("triggerMace", "true"));
            triggerTrident = Boolean.parseBoolean(p.getProperty("triggerTrident", "true"));
            triggerOther = Boolean.parseBoolean(p.getProperty("triggerOther", "false"));
            hopperTotem = Boolean.parseBoolean(p.getProperty("hopperTotem", "false"));
            hopperDelay = clamp(parse(p.getProperty("hopperDelay"), 0), 0, 10);
            autoCrystal = Boolean.parseBoolean(p.getProperty("autoCrystal", "false"));
            crystalRange = clamp(parse(p.getProperty("crystalRange"), 4), 3, 5);
            crystalDelay = clamp(parse(p.getProperty("crystalDelay"), 2), 0, 10);
            crystalMaxSelf = clamp(parse(p.getProperty("crystalMaxSelf"), 8), 2, 20);
            crystalPlace = Boolean.parseBoolean(p.getProperty("crystalPlace", "true"));
            crystalBreak = Boolean.parseBoolean(p.getProperty("crystalBreak", "true"));
            hitbox = Boolean.parseBoolean(p.getProperty("hitbox", "false"));
            hitboxSize = clamp(parse(p.getProperty("hitboxSize"), 3), 1, 10);
            autoAnchor = Boolean.parseBoolean(p.getProperty("autoAnchor", "false"));
            anchorCharges = clamp(parse(p.getProperty("anchorCharges"), 1), 1, 4);
            anchorDelay = clamp(parse(p.getProperty("anchorDelay"), 1), 0, 10);
            anchorGlowSlot = clamp(parse(p.getProperty("anchorGlowSlot"), 0), 0, 9);
            anchorBoomSlot = clamp(parse(p.getProperty("anchorBoomSlot"), 0), 0, 9);
            anchorSwapBack = Boolean.parseBoolean(p.getProperty("anchorSwapBack", "true"));
            placeDelay = clamp(parse(p.getProperty("placeDelay"), 0), 0, 4);
            hitDelay = clamp(parse(p.getProperty("hitDelay"), 0), 0, 10);
            freecamKey = parse(p.getProperty("freecamKey"), GLFW.GLFW_KEY_H);
            zoomKey = parse(p.getProperty("zoomKey"), GLFW.GLFW_KEY_C);
        } catch (IOException ignored) {
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("fastCrystal", Boolean.toString(fastCrystal));
        p.setProperty("fastExp", Boolean.toString(fastExp));
        p.setProperty("fastObsidian", Boolean.toString(fastObsidian));
        p.setProperty("chestEsp", Boolean.toString(chestEsp));
        p.setProperty("mouseTweaks", Boolean.toString(mouseTweaks));
        p.setProperty("blockEsp", Boolean.toString(blockEsp));
        p.setProperty("blockEspSet", blockEspSet);
        p.setProperty("triggerbot", Boolean.toString(triggerbot));
        p.setProperty("triggerPlayersOnly", Boolean.toString(triggerPlayersOnly));
        p.setProperty("triggerCharge", Integer.toString(triggerCharge));
        p.setProperty("triggerSword", Boolean.toString(triggerSword));
        p.setProperty("triggerAxe", Boolean.toString(triggerAxe));
        p.setProperty("triggerMace", Boolean.toString(triggerMace));
        p.setProperty("triggerTrident", Boolean.toString(triggerTrident));
        p.setProperty("triggerOther", Boolean.toString(triggerOther));
        p.setProperty("hopperTotem", Boolean.toString(hopperTotem));
        p.setProperty("hopperDelay", Integer.toString(hopperDelay));
        p.setProperty("autoCrystal", Boolean.toString(autoCrystal));
        p.setProperty("crystalRange", Integer.toString(crystalRange));
        p.setProperty("crystalDelay", Integer.toString(crystalDelay));
        p.setProperty("crystalMaxSelf", Integer.toString(crystalMaxSelf));
        p.setProperty("crystalPlace", Boolean.toString(crystalPlace));
        p.setProperty("crystalBreak", Boolean.toString(crystalBreak));
        p.setProperty("hitbox", Boolean.toString(hitbox));
        p.setProperty("hitboxSize", Integer.toString(hitboxSize));
        p.setProperty("autoAnchor", Boolean.toString(autoAnchor));
        p.setProperty("anchorCharges", Integer.toString(anchorCharges));
        p.setProperty("anchorDelay", Integer.toString(anchorDelay));
        p.setProperty("anchorGlowSlot", Integer.toString(anchorGlowSlot));
        p.setProperty("anchorBoomSlot", Integer.toString(anchorBoomSlot));
        p.setProperty("anchorSwapBack", Boolean.toString(anchorSwapBack));
        p.setProperty("placeDelay", Integer.toString(placeDelay));
        p.setProperty("hitDelay", Integer.toString(hitDelay));
        p.setProperty("freecamKey", Integer.toString(freecamKey));
        p.setProperty("zoomKey", Integer.toString(zoomKey));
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
