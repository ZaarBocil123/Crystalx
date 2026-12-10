package com.nastaropti;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWScrollCallback;

/**
 * The Hub, drawn and driven entirely by this class. It only needs a tiny drawing interface (Gfx) and polls
 * the mouse/keyboard through GLFW, so it does not depend on Minecraft's widget / input-event classes
 * (which changed a lot between 1.21.4, 1.21.11 and 26.x).
 *
 * Layout: one panel per category, side by side (CRYSTAL | PVP + KEYS | MISC), every module is a row with a
 * switch. Left click toggles a module, right click on a module opens / closes its settings.
 */
public final class HubUi {
    public interface Gfx {
        void fill(int x1, int y1, int x2, int y2, int argb);

        void gradient(int x1, int y1, int x2, int y2, int topArgb, int bottomArgb);

        void text(String s, int x, int y, int argb);

        int width(String s);
    }

    // ---- dark theme with a blue accent ----
    private static final int C_BG_TOP = 0xB0101010;
    private static final int C_BG_BOTTOM = 0xB0000000;
    private static final int C_PANEL = 0xF0161618;
    private static final int C_BORDER = 0xFF2E2E33;
    private static final int C_HEADER = 0xFF1F1F23;
    private static final int C_DIV = 0xFF38383C;
    private static final int C_TITLE = 0xFF9BE8FF;
    private static final int C_ROW_HOVER = 0xFF26262A;
    private static final int C_ACCENT = 0xFF5AAEFF;
    private static final int C_TEXT = 0xFFE6E6EA;
    private static final int C_TEXT_DIM = 0xFF8E8E93;
    private static final int C_SW_OFF = 0xFF3A3A3F;
    private static final int C_KNOB_OFF = 0xFFA8A8AE;
    private static final int C_SW_ON = 0xFF2F72D8;
    private static final int C_KNOB_ON = 0xFFFFFFFF;
    private static final int C_SUB_BG = 0xFF0E0E10;
    private static final int C_SLIDER = 0xFF2F72D8;

    // ---- layout ----
    private static final int COL_W_MAX = 150;
    private static final int COL_W_MIN = 96;
    private static final int COL_GAP = 8;
    private static final int EDGE = 8;
    private static final int PAD = 4;
    private static final int HEAD_H = 20;
    private static final int ROW = 18;
    private static final int FOOT_H = 12;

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
    // sliders: 0 place, 1 hit, 2 anchor charges, 3 anchor delay, 4 glow slot, 5 explode slot, 6 trigger sword, 7 totem delay, 8 hitbox size, 9 crystal range, 10 crystal delay, 11 crystal max self dmg, 12-15 trigger axe/mace/trident/other, 16 totem hotbar slot
    private static final int[] TRIG_SL = {6, 12, 13, 14, 15};
    private static final String[] SL_NAME = {"Place delay", "Hit delay", "Charges", "Step delay", "Glowstone slot", "Explode slot",
            "Swords", "Totem delay", "Hitbox size", "Range", "Delay", "Max self dmg",
            "Axes", "Mace", "Trident", "Other / fists", "Totem hotbar slot"};
    private static final int[] SL_MIN = {0, 0, 1, 0, 0, 0, 0, 0, 1, 3, 0, 2, 0, 0, 0, 0, 0};
    private static final int[] SL_MAX = {PLACE_MAX, HIT_MAX, 4, 10, 9, 9, 10, 10, 10, 5, 10, 20, 10, 10, 10, 10, 9};
    private final int[][] rSl = new int[17][4];
    private final int[] rTrigger = new int[4];
    private final int[] rTrigPlayers = new int[4];
    private final int[] rHopper = new int[4];
    private final int[] rAutoCrystal = new int[4];
    private final int[] rAcPlace = new int[4];
    private final int[] rAcBreak = new int[4];
    private final int[] rHitbox = new int[4];
    private final int[] rFastExp = new int[4];
    private final int[] rChestEsp = new int[4];
    private final int[] rMouseTweaks = new int[4];
    private final int[] rFreecam = new int[4];
    private final int[] rZoom = new int[4];
    // panels: crystal, pvp, keys, misc
    private final int[] pCrystal = new int[4];
    private final int[] pPvp = new int[4];
    private final int[] pKeys = new int[4];
    private final int[] pMisc = new int[4];
    private int colW = COL_W_MAX, hintY, contentH;
    private int scroll = 0, maxScroll = 0;

    /** Which sub-panel is expanded (right-click a module): 0 none, 1 Fast Crystal, 2 Auto Anchor, 3 Block ESP, 4 Triggerbot, 5 Inventory Totem, 6 Hitbox, 7 Auto Crystal. */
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

    /** True while waiting for a key bind: Esc then cancels the bind instead of closing the Hub. */
    public boolean isListening() {
        return listening != 0;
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
        return 5 + (open == 1 ? 2 : 0) + (open == 2 ? 5 : 0) + (open == 5 ? 2 : 0) + (open == 7 ? 4 : 0);
    }

    private int pvpRows() {
        return 2 + (open == 4 ? 6 : 0) + (open == 6 ? 1 : 0);
    }

    private int miscRows() {
        return 4 + (open == 3 ? BlockEspList.ALL.length : 0);
    }

    private static int panelH(int rows) {
        return HEAD_H + PAD + rows * ROW + PAD;
    }

    private void hide(int[] r) {
        set(r, 0, -100, 0, 0);
    }

    private void layout(int sw, int sh) {
        colW = Math.max(COL_W_MIN, Math.min(COL_W_MAX, (sw - EDGE * 2 - COL_GAP * 2) / 3));
        int totalW = colW * 3 + COL_GAP * 2;
        int x0 = sw / 2 - totalW / 2;

        int h1 = panelH(crystalRows());
        int h2 = panelH(pvpRows()) + COL_GAP + panelH(2);
        int h3 = panelH(miscRows());
        int hMax = Math.max(h1, Math.max(h2, h3));
        contentH = hMax + 4 + FOOT_H;
        maxScroll = Math.max(0, contentH - (sh - 8));
        scroll = Math.max(0, Math.min(maxScroll, scroll));
        int top = maxScroll > 0 ? 4 - scroll : Math.max(4, sh / 2 - contentH / 2);
        hintY = top + hMax + 4;

        for (int[] r : rSl) hide(r);
        hide(rAnchorBack);
        hide(rTrigPlayers);
        hide(rAcPlace);
        hide(rAcBreak);
        for (int[] r : rBlocks) hide(r);

        int rw = colW - PAD * 2;

        // ---- column 1: CRYSTAL ----
        int cx = x0;
        int x = cx + PAD;
        set(pCrystal, cx, top, colW, h1);
        int y = top + HEAD_H + PAD;
        set(rFastCrystal, x, y, rw, ROW);
        y += ROW;
        if (open == 1) {
            set(rSl[0], x, y, rw, ROW);
            set(rSl[1], x, y + ROW, rw, ROW);
            y += ROW * 2;
        }
        set(rFastObsidian, x, y, rw, ROW);
        y += ROW;
        set(rAutoAnchor, x, y, rw, ROW);
        y += ROW;
        if (open == 2) {
            for (int i = 2; i <= 5; i++) {
                set(rSl[i], x, y, rw, ROW);
                y += ROW;
            }
            set(rAnchorBack, x, y, rw, ROW);
            y += ROW;
        }
        set(rAutoCrystal, x, y, rw, ROW);
        y += ROW;
        if (open == 7) {
            for (int i = 9; i <= 11; i++) {
                set(rSl[i], x, y, rw, ROW);
                y += ROW;
            }
            int half = (rw - 2) / 2;
            set(rAcPlace, x, y, half, ROW);
            set(rAcBreak, x + half + 2, y, rw - half - 2, ROW);
            y += ROW;
        }
        set(rHopper, x, y, rw, ROW);
        y += ROW;
        if (open == 5) {
            set(rSl[7], x, y, rw, ROW);
            set(rSl[16], x, y + ROW, rw, ROW);
        }

        // ---- column 2: PVP + KEYS ----
        cx = x0 + colW + COL_GAP;
        x = cx + PAD;
        int hp = panelH(pvpRows());
        set(pPvp, cx, top, colW, hp);
        y = top + HEAD_H + PAD;
        set(rTrigger, x, y, rw, ROW);
        y += ROW;
        if (open == 4) {
            set(rTrigPlayers, x, y, rw, ROW);
            y += ROW;
            for (int i : TRIG_SL) {
                set(rSl[i], x, y, rw, ROW);
                y += ROW;
            }
        }
        set(rHitbox, x, y, rw, ROW);
        y += ROW;
        if (open == 6) set(rSl[8], x, y, rw, ROW);

        int ky = top + hp + COL_GAP;
        set(pKeys, cx, ky, colW, panelH(2));
        y = ky + HEAD_H + PAD;
        set(rFreecam, x, y, rw, ROW);
        set(rZoom, x, y + ROW, rw, ROW);

        // ---- column 3: MISC ----
        cx = x0 + (colW + COL_GAP) * 2;
        x = cx + PAD;
        set(pMisc, cx, top, colW, h3);
        y = top + HEAD_H + PAD;
        set(rFastExp, x, y, rw, ROW);
        y += ROW;
        set(rChestEsp, x, y, rw, ROW);
        y += ROW;
        set(rBlockEsp, x, y, rw, ROW);
        y += ROW;
        if (open == 3) {
            for (int i = 0; i < BlockEspList.ALL.length; i++) {
                set(rBlocks[i], x, y, rw, ROW);
                y += ROW;
            }
        }
        set(rMouseTweaks, x, y, rw, ROW);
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
            case 6 -> Config.trigSword;
            case 7 -> Config.hopperDelay;
            case 8 -> Config.hitboxSize;
            case 9 -> Config.crystalRange;
            case 10 -> Config.crystalDelay;
            case 11 -> Config.crystalMaxSelf;
            case 12 -> Config.trigAxe;
            case 13 -> Config.trigMace;
            case 14 -> Config.trigTrident;
            case 15 -> Config.trigOther;
            default -> Config.totemHotbarSlot;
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
            case 6 -> Config.trigSword = v;
            case 7 -> Config.hopperDelay = v;
            case 8 -> Config.hitboxSize = v;
            case 9 -> Config.crystalRange = v;
            case 10 -> Config.crystalDelay = v;
            case 11 -> Config.crystalMaxSelf = v;
            case 12 -> Config.trigAxe = v;
            case 13 -> Config.trigMace = v;
            case 14 -> Config.trigTrident = v;
            case 15 -> Config.trigOther = v;
            default -> Config.totemHotbarSlot = v;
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
        } else {
            listening = 0; // clicked elsewhere: cancel binding
        }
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

    /** Rectangle with the four corner pixels cut off. */
    private static void pill(Gfx g, int x, int y, int w, int h, int c) {
        g.fill(x + 1, y, x + w - 1, y + h, c);
        g.fill(x, y + 1, x + w, y + h - 1, c);
    }

    private static void rowBg(Gfx g, int[] r, boolean hover) {
        if (hover) g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], C_ROW_HOVER);
    }

    /** Active marker: a thin bar on the panel edge, like the module list of other clients. */
    private static void activeBar(Gfx g, int[] r) {
        g.fill(r[0] - PAD, r[1], r[0] - PAD + 2, r[1] + r[3], C_ACCENT);
    }

    private static void sw(Gfx g, int x, int y, boolean on) {
        pill(g, x, y, 16, 8, on ? C_SW_ON : C_SW_OFF);
        pill(g, on ? x + 9 : x + 1, y + 1, 6, 6, on ? C_KNOB_ON : C_KNOB_OFF);
    }

    /** "NAME ........ [switch]". swatch >= 0 draws a small colour square before the name (block list). */
    private void toggle(Gfx g, int[] r, String name, boolean on, boolean enabled, int mx, int my, int swatch) {
        rowBg(g, r, in(r, mx, my));
        boolean act = on && enabled;
        if (act) activeBar(g, r);
        int ty = r[1] + (r[3] - 8) / 2;
        int tx = r[0] + 4;
        if (swatch >= 0) {
            g.fill(tx, r[1] + 5, tx + 6, r[1] + r[3] - 5, 0xFF000000 | swatch);
            tx += 10;
        }
        String label = trim(g, name.toUpperCase(), r[2] - (tx - r[0]) - 26);
        g.text(label, tx, ty, act ? C_ACCENT : (enabled ? C_TEXT : C_TEXT_DIM));
        if (enabled) {
            sw(g, r[0] + r[2] - 20, r[1] + (r[3] - 8) / 2, on);
        } else {
            g.text("N/A", r[0] + r[2] - 4 - g.width("N/A"), ty, C_TEXT_DIM);
        }
    }

    private void toggle(Gfx g, int[] r, String name, boolean on, boolean enabled, int mx, int my) {
        toggle(g, r, name, on, enabled, mx, my, -1);
    }

    /** Small centred on/off button (Place / Break). */
    private void chip(Gfx g, int[] r, String name, boolean on, int mx, int my) {
        pill(g, r[0], r[1] + 1, r[2], r[3] - 2, on ? C_SW_ON : (in(r, mx, my) ? C_ROW_HOVER : C_SW_OFF));
        String s = name.toUpperCase();
        g.text(s, r[0] + (r[2] - g.width(s)) / 2, r[1] + (r[3] - 8) / 2, on ? C_KNOB_ON : C_TEXT_DIM);
    }

    /** Key bind row: "FREECAM ...... [H]". */
    private void keyRow(Gfx g, int[] r, String name, String key, boolean active, int mx, int my) {
        rowBg(g, r, in(r, mx, my));
        if (active) activeBar(g, r);
        int ty = r[1] + (r[3] - 8) / 2;
        g.text(name.toUpperCase(), r[0] + 4, ty, active ? C_ACCENT : C_TEXT);
        g.text(key, r[0] + r[2] - 4 - g.width(key), ty, active ? C_ACCENT : C_TEXT_DIM);
    }

    private void slider(Gfx g, int i, int mx, int my) {
        int[] r = rSl[i];
        int value = sliderValue(i);
        boolean hover = in(r, mx, my);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], hover ? C_ROW_HOVER : C_SUB_BG);
        int filled = (int) (((value - SL_MIN[i]) / (double) (SL_MAX[i] - SL_MIN[i])) * (r[2] - 2));
        g.fill(r[0] + 1, r[1] + r[3] - 3, r[0] + 1 + filled, r[1] + r[3] - 1, C_SLIDER);
        int ty = r[1] + (r[3] - 8) / 2 - 1;
        String v;
        if (i == 2) v = value + (value == 1 ? " glowstone" : " glowstones");
        else if (i == 4 || i == 5) v = value == 0 ? "auto" : "slot " + value;
        else if (i == 6 || i >= 12) v = value == 0 ? "OFF" : value * 10 + "%";
        else if (i == 7 || i == 10) v = value == 0 ? "instant" : value + (value == 1 ? " tick" : " ticks");
        else if (i == 8) v = "+" + (value / 10) + "." + (value % 10) + " blocks";
        else if (i == 9) v = value + " blocks";
        else if (i == 11) v = value + " hp";
        else if (i == 16) v = value == 0 ? "OFF" : "slot " + value;
        else v = value == 0 ? "instant" : value + (value == 1 ? " tick" : " ticks");
        g.text(trim(g, SL_NAME[i], r[2] - g.width(v) - 16), r[0] + 4, ty, C_TEXT);
        g.text(v, r[0] + r[2] - 4 - g.width(v), ty, C_TEXT_DIM);
    }

    private static String keyLabel(int code, boolean waiting) {
        return waiting ? "[ ... ]" : "[" + Config.keyName(code) + "]";
    }

    private void panel(Gfx g, int[] p, String title) {
        g.fill(p[0], p[1], p[0] + p[2], p[1] + p[3], C_PANEL);
        g.fill(p[0], p[1], p[0] + p[2], p[1] + HEAD_H, C_HEADER);
        g.fill(p[0], p[1] + HEAD_H, p[0] + p[2], p[1] + HEAD_H + 1, C_DIV);
        border(g, p[0], p[1], p[2], p[3], C_BORDER);
        g.fill(p[0] + 6, p[1] + 6, p[0] + 12, p[1] + 12, C_ACCENT);
        g.text(title, p[0] + 17, p[1] + (HEAD_H - 8) / 2, C_TITLE);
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
        layout(sw, sh); // re-layout in case a right click opened / closed a settings list

        g.gradient(0, 0, sw, sh, C_BG_TOP, C_BG_BOTTOM);

        // ---- CRYSTAL ----
        panel(g, pCrystal, "CRYSTAL");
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
            chip(g, rAcPlace, "Place", Config.crystalPlace, mx, my);
            chip(g, rAcBreak, "Break", Config.crystalBreak, mx, my);
        }
        toggle(g, rHopper, "Inventory Totem", Config.hopperTotem, true, mx, my);
        if (open == 5) {
            slider(g, 7, mx, my);
            slider(g, 16, mx, my);
        }

        // ---- PVP ----
        panel(g, pPvp, "PVP");
        toggle(g, rTrigger, "Triggerbot", Config.triggerbot, true, mx, my);
        if (open == 4) {
            toggle(g, rTrigPlayers, "Players only", Config.triggerPlayersOnly, true, mx, my);
            for (int i : TRIG_SL) slider(g, i, mx, my);
        }
        toggle(g, rHitbox, "Expand Hitbox", Config.hitbox, true, mx, my);
        if (open == 6) slider(g, 8, mx, my);

        // ---- KEYS ----
        panel(g, pKeys, "KEYS");
        keyRow(g, rFreecam, "Freecam", keyLabel(Config.freecamKey, listening == 1), listening == 1, mx, my);
        keyRow(g, rZoom, "Zoom", keyLabel(Config.zoomKey, listening == 2), listening == 2, mx, my);

        // ---- MISC ----
        panel(g, pMisc, "MISC");
        toggle(g, rFastExp, "Fast EXP", Config.fastExp, true, mx, my);
        toggle(g, rChestEsp, "Chest ESP", Config.chestEsp, true, mx, my);
        toggle(g, rBlockEsp, "Block ESP", Config.blockEsp, true, mx, my);
        if (open == 3) {
            for (int i = 0; i < BlockEspList.ALL.length; i++) {
                BlockEspList.Entry e = BlockEspList.ALL[i];
                toggle(g, rBlocks[i], e.label(), BlockEspList.isOn(e.key()), true, mx, my, e.color());
            }
        }
        toggle(g, rMouseTweaks, "Mouse Tweaks", Config.mouseTweaks, MouseTweaksToggle.available(), mx, my);

        // hint line under the panels
        String hint = listening != 0 ? "Press a key  (Esc = cancel, Del = none)" : "Right-click a module for settings   |   Esc = close";
        g.text(hint, sw / 2 - g.width(hint) / 2, hintY + 2, listening != 0 ? C_ACCENT : C_TEXT_DIM);

        // scrollbar (only when the Hub is taller than the screen)
        if (maxScroll > 0) {
            int trackH = sh - 8;
            int thumbH = Math.max(16, (int) (trackH * (double) trackH / contentH));
            int thumbY = 4 + (int) ((trackH - thumbH) * (scroll / (double) maxScroll));
            int bx = sw - 5;
            g.fill(bx, 4, bx + 3, 4 + trackH, C_DIV);
            g.fill(bx, thumbY, bx + 3, thumbY + thumbH, C_SLIDER);
        }
    }
}
