package com.nastaropti;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWScrollCallback;

/**
 * The Hub, drawn and driven entirely by this class. It only needs a tiny drawing interface (Gfx) and polls
 * the mouse/keyboard through GLFW, so it does not depend on Minecraft's widget / input-event classes
 * (which changed a lot between 1.21.4, 1.21.11 and 26.x).
 *
 * Left click toggles an option. Right click on "Fast Crystal" shows / hides its delay settings.
 */
public final class HubUi {
    public interface Gfx {
        void fill(int x1, int y1, int x2, int y2, int argb);

        void gradient(int x1, int y1, int x2, int y2, int topArgb, int bottomArgb);

        void text(String s, int x, int y, int argb);

        int width(String s);
    }

    // ---- gray theme ----
    private static final int C_BG_TOP = 0xB0101010;
    private static final int C_BG_BOTTOM = 0xB0000000;
    private static final int C_PANEL = 0xF01C1C1E;
    private static final int C_BORDER = 0xFF4A4A4E;
    private static final int C_TITLEBAR = 0xFF2A2A2D;
    private static final int C_DIV = 0xFF38383C;
    private static final int C_TITLE = 0xFFFFFFFF;
    private static final int C_SECTION = 0xFF8E8E93;
    private static final int C_BTN = 0xFF2C2C2F;
    private static final int C_BTN_HOVER = 0xFF3E3E42;
    private static final int C_BTN_ON = 0xFF48484C;
    private static final int C_BTN_BORDER = 0xFF4A4A4E;
    private static final int C_ACCENT = 0xFFE5E5EA;
    private static final int C_TEXT = 0xFFF2F2F7;
    private static final int C_TEXT_DIM = 0xFF8E8E93;
    private static final int C_SLIDER = 0xFF6A6A70;

    // ---- layout ----
    private static final int PANEL_W = 250;
    private static final int PAD = 10;
    private static final int HEAD_H = 24;
    private static final int SEC_H = 14;
    private static final int ROW = 22;
    private static final int BTN_H = 18;
    private static final int GAP = 6;

    private static final int PLACE_MAX = 4;
    private static final int HIT_MAX = 10;

    private final Runnable closeAction;

    // layout rects: {x, y, w, h}
    private final int[] rFastCrystal = new int[4];
    private final int[] rFastObsidian = new int[4];
    private final int[] rAutoAnchor = new int[4];
    private final int[] rBlockEsp = new int[4];
    private final int[] rAnchorBack = new int[4];
    private final int[][] rBlocks = new int[BlockEspList.ALL.length][4];
    // sliders: 0 place, 1 hit, 2 anchor charges, 3 anchor delay, 4 glow slot, 5 explode slot, 6 trigger charge, 7 hopper delay, 8 hitbox size, 9 crystal range, 10 crystal delay, 11 crystal max self dmg
    private static final String[] SL_NAME = {"Place delay", "Hit delay", "Charges", "Step delay", "Glowstone slot", "Explode slot",
            "Min charge", "Totem delay", "Hitbox size", "Range", "Delay", "Max self dmg"};
    private static final int[] SL_MIN = {0, 0, 1, 0, 0, 0, 0, 0, 1, 3, 0, 2};
    private static final int[] SL_MAX = {PLACE_MAX, HIT_MAX, 4, 10, 9, 9, 10, 10, 10, 5, 10, 20};
    private final int[][] rSl = new int[12][4];
    private final int[] rTrigger = new int[4];
    private final int[] rTrigPlayers = new int[4];
    private final int[] rHopper = new int[4];
    private final int[] rAutoCrystal = new int[4];
    private final int[] rAcPlace = new int[4];
    private final int[] rAcBreak = new int[4];
    private final int[][] rTw = new int[5][4];
    private static final String[] TW_NAME = {"Swords", "Axes", "Mace", "Trident", "Other / fists"};
    private final int[] rHitbox = new int[4];
    private final int[] rFastExp = new int[4];
    private final int[] rChestEsp = new int[4];
    private final int[] rMouseTweaks = new int[4];
    private final int[] rFreecam = new int[4];
    private final int[] rZoom = new int[4];
    private final int[] rDone = new int[4];
    private int px, py, panelH, yCrystal, yPvp, yMisc, yKeys;
    private int scroll = 0, maxScroll = 0;

    /** Which sub-panel is expanded (right-click a toggle): 0 none, 1 Fast Crystal, 2 Auto Anchor, 3 Block ESP, 4 Triggerbot, 5 Hopper Totem, 6 Hitbox, 7 Auto Crystal. */
    private int open = 0;
    // 0 = idle, 1 = waiting for Freecam key, 2 = waiting for Zoom key
    private int listening = 0;
    // -1 = none, otherwise the slider index (see SL_NAME)
    private int dragging = -1;
    private boolean leftWasDown = true; // true so a click that was already held when the Hub opened is ignored
    private boolean rightWasDown = true;
    private final boolean[] keyWas = new boolean[GLFW.GLFW_KEY_LAST + 1];
    private final boolean[] mouseWas = new boolean[8];

    public HubUi(Runnable closeAction) {
        this.closeAction = closeAction;
    }

    private static boolean in(int[] r, int mx, int my) {
        return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
    }

    private static void set(int[] r, int x, int y, int w, int h) {
        r[0] = x;
        r[1] = y;
        r[2] = w;
        r[3] = h;
    }

    private int crystalRows() {
        return 5 + (open == 1 ? 2 : 0) + (open == 2 ? 5 : 0) + (open == 5 ? 1 : 0) + (open == 7 ? 5 : 0);
    }

    private int pvpRows() {
        return 2 + (open == 4 ? 7 : 0) + (open == 6 ? 1 : 0);
    }

    private int miscRows() {
        return 4 + (open == 3 ? (BlockEspList.ALL.length + 1) / 2 : 0);
    }

    private static final int[] OFF = {0, -100, 0, 0};

    private void hide(int[] r) {
        set(r, 0, -100, 0, 0);
    }

    private void layout(int sw, int sh) {
        panelH = HEAD_H + 6
                + (SEC_H + crystalRows() * ROW + GAP)   // CRYSTAL
                + (SEC_H + pvpRows() * ROW + GAP)       // PVP
                + (SEC_H + miscRows() * ROW + GAP)      // MISC
                + (SEC_H + ROW + GAP)                   // KEYS
                + BTN_H + PAD;                          // Done
        px = sw / 2 - PANEL_W / 2;
        maxScroll = Math.max(0, panelH - (sh - 8));
        scroll = Math.max(0, Math.min(maxScroll, scroll));
        py = maxScroll > 0 ? 4 - scroll : Math.max(4, sh / 2 - panelH / 2);
        int x = px + PAD;
        int w = PANEL_W - PAD * 2;

        int y = py + HEAD_H + 6;

        for (int[] r : rSl) hide(r);
        hide(rAnchorBack);
        hide(rTrigPlayers);
        hide(rAcPlace);
        hide(rAcBreak);
        for (int[] r : rTw) hide(r);
        for (int[] r : rBlocks) hide(r);

        // CRYSTAL
        yCrystal = y;
        y += SEC_H;
        set(rFastCrystal, x, y, w, BTN_H);
        y += ROW;
        if (open == 1) {
            set(rSl[0], x, y, w, BTN_H);
            set(rSl[1], x, y + ROW, w, BTN_H);
            y += ROW * 2;
        }
        set(rFastObsidian, x, y, w, BTN_H);
        y += ROW;
        set(rAutoAnchor, x, y, w, BTN_H);
        y += ROW;
        if (open == 2) {
            for (int i = 2; i <= 5; i++) {
                set(rSl[i], x, y, w, BTN_H);
                y += ROW;
            }
            set(rAnchorBack, x, y, w, BTN_H);
            y += ROW;
        }
        set(rAutoCrystal, x, y, w, BTN_H);
        y += ROW;
        if (open == 7) {
            for (int i = 9; i <= 11; i++) {
                set(rSl[i], x, y, w, BTN_H);
                y += ROW;
            }
            int half = (w - 4) / 2;
            set(rAcPlace, x, y, half, BTN_H);
            set(rAcBreak, x + half + 4, y, half, BTN_H);
            y += ROW;
        }
        set(rHopper, x, y, w, BTN_H);
        y += ROW;
        if (open == 5) {
            set(rSl[7], x, y, w, BTN_H);
            y += ROW;
        }
        y += GAP;

        // PVP
        yPvp = y;
        y += SEC_H;
        set(rTrigger, x, y, w, BTN_H);
        y += ROW;
        if (open == 4) {
            set(rTrigPlayers, x, y, w, BTN_H);
            set(rSl[6], x, y + ROW, w, BTN_H);
            y += ROW * 2;
            for (int i = 0; i < rTw.length; i++) {
                set(rTw[i], x, y, w, BTN_H);
                y += ROW;
            }
        }
        set(rHitbox, x, y, w, BTN_H);
        y += ROW;
        if (open == 6) {
            set(rSl[8], x, y, w, BTN_H);
            y += ROW;
        }
        y += GAP;

        // MISC
        yMisc = y;
        y += SEC_H;
        set(rFastExp, x, y, w, BTN_H);
        y += ROW;
        set(rChestEsp, x, y, w, BTN_H);
        y += ROW;
        set(rBlockEsp, x, y, w, BTN_H);
        y += ROW;
        if (open == 3) {
            int half = (w - 4) / 2;
            for (int i = 0; i < BlockEspList.ALL.length; i++) {
                set(rBlocks[i], x + (i % 2) * (half + 4), y + (i / 2) * ROW, half, BTN_H);
            }
            y += ((BlockEspList.ALL.length + 1) / 2) * ROW;
        }
        set(rMouseTweaks, x, y, w, BTN_H);
        y += ROW + GAP;

        // KEYS
        yKeys = y;
        y += SEC_H;
        int half = (w - 4) / 2;
        set(rFreecam, x, y, half, BTN_H);
        set(rZoom, x + half + 4, y, half, BTN_H);
        y += ROW + GAP;

        set(rDone, x, y, w, BTN_H);
    }

    // ---- input (polled) ----
    private void startListening(int which, long win) {
        listening = which;
        for (int k = 32; k <= GLFW.GLFW_KEY_LAST; k++) {
            keyWas[k] = GLFW.glfwGetKey(win, k) == GLFW.GLFW_PRESS;
        }
        for (int b = 0; b < mouseWas.length; b++) {
            mouseWas[b] = GLFW.glfwGetMouseButton(win, b) == GLFW.GLFW_PRESS;
        }
    }

    private void toggleListening(int which, long win) {
        if (listening == which) listening = 0;
        else startListening(which, win);
    }

    private void assign(int code) {
        if (listening == 1) Config.freecamKey = code;
        else if (listening == 2) Config.zoomKey = code;
        Config.save();
        listening = 0;
    }

    private static void toggleAfter(Runnable r) {
        Config.save();
        if (r != null) r.run();
    }

    private static int sliderValue(int i) {
        return switch (i) {
            case 0 -> Config.placeDelay;
            case 1 -> Config.hitDelay;
            case 2 -> Config.anchorCharges;
            case 3 -> Config.anchorDelay;
            case 4 -> Config.anchorGlowSlot;
            case 5 -> Config.anchorBoomSlot;
            case 6 -> Config.triggerCharge;
            case 7 -> Config.hopperDelay;
            case 8 -> Config.hitboxSize;
            case 9 -> Config.crystalRange;
            case 10 -> Config.crystalDelay;
            default -> Config.crystalMaxSelf;
        };
    }

    private void setSlider(int i, int mx) {
        int[] r = rSl[i];
        double t = (mx - r[0]) / (double) r[2];
        int v = SL_MIN[i] + (int) Math.round(Math.max(0.0, Math.min(1.0, t)) * (SL_MAX[i] - SL_MIN[i]));
        switch (i) {
            case 0 -> Config.placeDelay = v;
            case 1 -> Config.hitDelay = v;
            case 2 -> Config.anchorCharges = v;
            case 3 -> Config.anchorDelay = v;
            case 4 -> Config.anchorGlowSlot = v;
            case 5 -> Config.anchorBoomSlot = v;
            case 6 -> Config.triggerCharge = v;
            case 7 -> Config.hopperDelay = v;
            case 8 -> Config.hitboxSize = v;
            case 9 -> Config.crystalRange = v;
            case 10 -> Config.crystalDelay = v;
            default -> Config.crystalMaxSelf = v;
        }
    }

    private void onClick(int mx, int my, long win) {
        for (int i = 0; i < rSl.length; i++) {
            if (in(rSl[i], mx, my)) {
                dragging = i;
                setSlider(i, mx);
                return;
            }
        }
        for (int i = 0; i < rBlocks.length; i++) {
            if (in(rBlocks[i], mx, my)) {
                BlockEspList.toggle(BlockEspList.ALL[i].key());
                toggleAfter(NastaroptiClient::clearTargets);
                return;
            }
        }
        if (in(rFastCrystal, mx, my)) {
            Config.fastCrystal = !Config.fastCrystal;
            toggleAfter(null);
        } else if (in(rFastObsidian, mx, my)) {
            Config.fastObsidian = !Config.fastObsidian;
            toggleAfter(null);
        } else if (in(rAutoAnchor, mx, my)) {
            Config.autoAnchor = !Config.autoAnchor;
            toggleAfter(null);
        } else if (in(rTrigger, mx, my)) {
            Config.triggerbot = !Config.triggerbot;
            toggleAfter(null);
        } else if (open == 4 && in(rTrigPlayers, mx, my)) {
            Config.triggerPlayersOnly = !Config.triggerPlayersOnly;
            toggleAfter(null);
        } else if (in(rAutoCrystal, mx, my)) {
            Config.autoCrystal = !Config.autoCrystal;
            toggleAfter(null);
        } else if (open == 7 && in(rAcPlace, mx, my)) {
            Config.crystalPlace = !Config.crystalPlace;
            toggleAfter(null);
        } else if (open == 7 && in(rAcBreak, mx, my)) {
            Config.crystalBreak = !Config.crystalBreak;
            toggleAfter(null);
        } else if (in(rHopper, mx, my)) {
            Config.hopperTotem = !Config.hopperTotem;
            toggleAfter(null);
        } else if (open == 4 && clickWeapon(mx, my)) {
            toggleAfter(null);
        } else if (in(rHitbox, mx, my)) {
            Config.hitbox = !Config.hitbox;
            toggleAfter(null);
        } else if (open == 2 && in(rAnchorBack, mx, my)) {
            Config.anchorSwapBack = !Config.anchorSwapBack;
            toggleAfter(null);
        } else if (in(rFastExp, mx, my)) {
            Config.fastExp = !Config.fastExp;
            toggleAfter(null);
        } else if (in(rChestEsp, mx, my)) {
            Config.chestEsp = !Config.chestEsp;
            toggleAfter(NastaroptiClient::clearTargets);
        } else if (in(rBlockEsp, mx, my)) {
            Config.blockEsp = !Config.blockEsp;
            toggleAfter(NastaroptiClient::clearTargets);
        } else if (in(rMouseTweaks, mx, my)) {
            Config.mouseTweaks = !Config.mouseTweaks;
            toggleAfter(MouseTweaksToggle::apply);
        } else if (in(rFreecam, mx, my)) {
            toggleListening(1, win);
        } else if (in(rZoom, mx, my)) {
            toggleListening(2, win);
        } else if (in(rDone, mx, my)) {
            Config.save();
            closeAction.run();
        } else {
            listening = 0; // clicked elsewhere: cancel binding
        }
    }

    private boolean clickWeapon(int mx, int my) {
        for (int i = 0; i < rTw.length; i++) {
            if (!in(rTw[i], mx, my)) continue;
            switch (i) {
                case 0 -> Config.triggerSword = !Config.triggerSword;
                case 1 -> Config.triggerAxe = !Config.triggerAxe;
                case 2 -> Config.triggerMace = !Config.triggerMace;
                case 3 -> Config.triggerTrident = !Config.triggerTrident;
                default -> Config.triggerOther = !Config.triggerOther;
            }
            return true;
        }
        return false;
    }

    private static boolean weaponOn(int i) {
        return switch (i) {
            case 0 -> Config.triggerSword;
            case 1 -> Config.triggerAxe;
            case 2 -> Config.triggerMace;
            case 3 -> Config.triggerTrident;
            default -> Config.triggerOther;
        };
    }

    private void onRightClick(int mx, int my) {
        int target = 0;
        if (in(rFastCrystal, mx, my)) target = 1;
        else if (in(rAutoAnchor, mx, my)) target = 2;
        else if (in(rBlockEsp, mx, my)) target = 3;
        else if (in(rTrigger, mx, my)) target = 4;
        else if (in(rHopper, mx, my)) target = 5;
        else if (in(rAutoCrystal, mx, my)) target = 7;
        else if (in(rHitbox, mx, my)) target = 6;
        if (target != 0) {
            open = open == target ? 0 : target;
            dragging = -1;
        }
    }

    private void poll(int mx, int my) {
        long win = GLFW.glfwGetCurrentContext();
        if (win == 0L) return;

        boolean left = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (left && !leftWasDown) onClick(mx, my, win);
        if (!left) {
            if (dragging >= 0) Config.save();
            dragging = -1;
        }
        if (left && dragging >= 0) setSlider(dragging, mx);
        leftWasDown = left;

        boolean right = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (right && !rightWasDown) onRightClick(mx, my);
        rightWasDown = right;

        if (listening != 0) {
            // middle / side mouse buttons can be bound
            for (int b = 2; b < mouseWas.length; b++) {
                boolean d = GLFW.glfwGetMouseButton(win, b) == GLFW.GLFW_PRESS;
                if (d && !mouseWas[b]) {
                    assign(Config.MOUSE_BASE + b);
                    mouseWas[b] = true;
                    return;
                }
                mouseWas[b] = d;
            }
            for (int k = 32; k <= GLFW.GLFW_KEY_LAST; k++) {
                boolean d = GLFW.glfwGetKey(win, k) == GLFW.GLFW_PRESS;
                if (d && !keyWas[k]) {
                    keyWas[k] = true;
                    if (k == GLFW.GLFW_KEY_ESCAPE) {
                        listening = 0; // Esc cancels
                    } else if (k == GLFW.GLFW_KEY_BACKSPACE || k == GLFW.GLFW_KEY_DELETE) {
                        assign(-1); // unbind
                    } else if (k != Config.HUB_KEY) {
                        assign(k); // the Hub key is reserved
                    }
                    return;
                }
                keyWas[k] = d;
            }
        }
    }

    // ---- rendering ----
    private static void border(Gfx g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    private static String trim(Gfx g, String s, int maxW) {
        if (g.width(s) <= maxW) return s;
        String t = s;
        while (t.length() > 1 && g.width(t + "..") > maxW) t = t.substring(0, t.length() - 1);
        return t + "..";
    }

    private static void box(Gfx g, int[] r, boolean on, boolean hover) {
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], hover ? C_BTN_HOVER : (on ? C_BTN_ON : C_BTN));
        border(g, r[0], r[1], r[2], r[3], C_BTN_BORDER);
        if (on) g.fill(r[0] + 1, r[1] + 1, r[0] + 3, r[1] + r[3] - 1, C_ACCENT);
    }

    /** "Name ........ ON/OFF": label on the left, state on the right. */
    private void toggle(Gfx g, int[] r, String name, boolean on, boolean enabled, int mx, int my) {
        box(g, r, on && enabled, in(r, mx, my));
        int ty = r[1] + (r[3] - 8) / 2;
        g.text(name, r[0] + 8, ty, enabled ? C_TEXT : C_TEXT_DIM);
        String st = enabled ? (on ? "ON" : "OFF") : "N/A";
        g.text(st, r[0] + r[2] - 6 - g.width(st), ty, enabled && on ? C_ACCENT : C_TEXT_DIM);
    }

    /** Centered button (key binds, Done). */
    private void plain(Gfx g, int[] r, String text, boolean active, int mx, int my) {
        box(g, r, false, in(r, mx, my));
        if (active) border(g, r[0], r[1], r[2], r[3], C_ACCENT);
        String s = trim(g, text, r[2] - 6);
        g.text(s, r[0] + (r[2] - g.width(s)) / 2, r[1] + (r[3] - 8) / 2, active ? C_ACCENT : C_TEXT);
    }

    private void slider(Gfx g, int i, int mx, int my) {
        int[] r = rSl[i];
        int value = sliderValue(i);
        boolean hover = in(r, mx, my);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], hover ? C_BTN_HOVER : C_BTN);
        int filled = (int) (((value - SL_MIN[i]) / (double) (SL_MAX[i] - SL_MIN[i])) * (r[2] - 2));
        g.fill(r[0] + 1, r[1] + 1, r[0] + 1 + filled, r[1] + r[3] - 1, C_SLIDER);
        border(g, r[0], r[1], r[2], r[3], C_BTN_BORDER);
        int ty = r[1] + (r[3] - 8) / 2;
        g.text(SL_NAME[i], r[0] + 8, ty, C_TEXT);
        String v;
        if (i == 2) v = value + (value == 1 ? " glowstone" : " glowstones");
        else if (i == 4 || i == 5) v = value == 0 ? "auto" : "slot " + value;
        else if (i == 6) v = value == 0 ? "any" : value * 10 + "%";
        else if (i == 7 || i == 10) v = value == 0 ? "instant" : value + (value == 1 ? " tick" : " ticks");
        else if (i == 8) v = "+" + (value / 10) + "." + (value % 10) + " blocks";
        else if (i == 9) v = value + " blocks";
        else if (i == 11) v = value + " hp";
        else v = value == 0 ? "instant" : value + (value == 1 ? " tick" : " ticks");
        g.text(v, r[0] + r[2] - 6 - g.width(v), ty, C_TEXT);
    }

    private static String keyLabel(int code, boolean waiting) {
        return waiting ? "[ ... ]" : "[" + Config.keyName(code) + "]";
    }

    private void section(Gfx g, String title, int y) {
        int x = px + PAD;
        g.text(title, x, y + 1, C_SECTION);
        g.fill(x + g.width(title) + 6, y + 5, px + PANEL_W - PAD, y + 6, C_DIV);
    }

    // ---- scrolling ----
    // Scroll wheel events are collected by a GLFW callback chained in front of Minecraft's own (same trick as the
    // zoom in NastaroptiClient), so no Minecraft input class is needed. It always passes the event on.
    private static boolean scrollHooked = false;
    private static double scrollAcc = 0;
    private static long lastRender = 0;

    private static void hookScroll(long win) {
        if (scrollHooked || win == 0L) return;
        scrollHooked = true;
        final GLFWScrollCallback[] prev = new GLFWScrollCallback[1];
        prev[0] = GLFW.glfwSetScrollCallback(win, (w, xo, yo) -> {
            if (System.nanoTime() - lastRender < 300_000_000L) scrollAcc += yo;
            if (prev[0] != null) prev[0].invoke(w, xo, yo);
        });
    }

    public void render(Gfx g, int mx, int my, int sw, int sh) {
        hookScroll(GLFW.glfwGetCurrentContext());
        lastRender = System.nanoTime();
        if (scrollAcc != 0) {
            scroll -= (int) Math.round(scrollAcc * 24);
            scrollAcc = 0;
        }
        layout(sw, sh);
        poll(mx, my);
        layout(sw, sh); // re-layout in case a right click opened / closed the crystal settings

        g.gradient(0, 0, sw, sh, C_BG_TOP, C_BG_BOTTOM);
        g.fill(px, py, px + PANEL_W, py + panelH, C_PANEL);
        g.fill(px, py, px + PANEL_W, py + HEAD_H, C_TITLEBAR);
        g.fill(px, py + HEAD_H, px + PANEL_W, py + HEAD_H + 1, C_DIV);
        border(g, px, py, PANEL_W, panelH, C_BORDER);

        String title = "Nastaropti Hub";
        g.text(title, px + PANEL_W / 2 - g.width(title) / 2, py + (HEAD_H - 8) / 2, C_TITLE);

        section(g, "CRYSTAL  (right-click: settings)", yCrystal);
        toggle(g, rFastCrystal, "Fast Crystal", Config.fastCrystal, true, mx, my);
        if (open == 1) {
            slider(g, 0, mx, my);
            slider(g, 1, mx, my);
        }
        toggle(g, rFastObsidian, "Fast Obsidian", Config.fastObsidian, true, mx, my);
        toggle(g, rAutoAnchor, "Auto Anchor", Config.autoAnchor, true, mx, my);
        if (open == 2) {
            for (int i = 2; i <= 5; i++) slider(g, i, mx, my);
            toggle(g, rAnchorBack, "Swap back", Config.anchorSwapBack, true, mx, my);
        }
        toggle(g, rAutoCrystal, "Auto Crystal", Config.autoCrystal, true, mx, my);
        if (open == 7) {
            for (int i = 9; i <= 11; i++) slider(g, i, mx, my);
            toggle(g, rAcPlace, "Place", Config.crystalPlace, true, mx, my);
            toggle(g, rAcBreak, "Break", Config.crystalBreak, true, mx, my);
        }
        toggle(g, rHopper, "Hopper Totem", Config.hopperTotem, true, mx, my);
        if (open == 5) slider(g, 7, mx, my);

        section(g, "PVP  (right-click: settings)", yPvp);
        toggle(g, rTrigger, "Triggerbot", Config.triggerbot, true, mx, my);
        if (open == 4) {
            toggle(g, rTrigPlayers, "Players only", Config.triggerPlayersOnly, true, mx, my);
            slider(g, 6, mx, my);
            for (int i = 0; i < rTw.length; i++) toggle(g, rTw[i], TW_NAME[i], weaponOn(i), true, mx, my);
        }
        toggle(g, rHitbox, "Expand Hitbox", Config.hitbox, true, mx, my);
        if (open == 6) slider(g, 8, mx, my);

        section(g, "MISC  (right-click Block ESP: pick blocks)", yMisc);
        toggle(g, rFastExp, "Fast EXP", Config.fastExp, true, mx, my);
        toggle(g, rChestEsp, "Chest ESP", Config.chestEsp, true, mx, my);
        toggle(g, rBlockEsp, "Block ESP", Config.blockEsp, true, mx, my);
        if (open == 3) {
            for (int i = 0; i < BlockEspList.ALL.length; i++) {
                BlockEspList.Entry e = BlockEspList.ALL[i];
                boolean on = BlockEspList.isOn(e.key());
                int[] r = rBlocks[i];
                box(g, r, on, in(r, mx, my));
                g.fill(r[0] + 6, r[1] + 5, r[0] + 14, r[1] + r[3] - 5, 0xFF000000 | e.color());
                g.text(trim(g, e.label(), r[2] - 24), r[0] + 18, r[1] + (r[3] - 8) / 2, on ? C_TEXT : C_TEXT_DIM);
            }
        }
        toggle(g, rMouseTweaks, "Mouse Tweaks", Config.mouseTweaks, MouseTweaksToggle.available(), mx, my);

        section(g, listening != 0 ? "KEYS  -  press a key (Esc = cancel, Del = none)" : "KEYS", yKeys);
        plain(g, rFreecam, "Freecam " + keyLabel(Config.freecamKey, listening == 1), listening == 1, mx, my);
        plain(g, rZoom, "Zoom " + keyLabel(Config.zoomKey, listening == 2), listening == 2, mx, my);

        plain(g, rDone, "Done", false, mx, my);

        // scrollbar (only when the Hub is taller than the screen)
        if (maxScroll > 0) {
            int trackH = sh - 8;
            int thumbH = Math.max(16, (int) (trackH * (double) trackH / panelH));
            int thumbY = 4 + (int) ((trackH - thumbH) * (scroll / (double) maxScroll));
            int bx = px + PANEL_W + 4;
            g.fill(bx, 4, bx + 3, 4 + trackH, C_DIV);
            g.fill(bx, thumbY, bx + 3, thumbY + thumbH, C_SLIDER);
        }
    }
}
