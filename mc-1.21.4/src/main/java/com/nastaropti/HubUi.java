package com.nastaropti;

import java.util.IdentityHashMap;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWScrollCallback;

/**
 * The Hub, drawn and driven entirely by this class, styled after the Meteor Client click GUI.
 * It only needs a tiny drawing interface (Gfx) and polls the mouse/keyboard through GLFW, so it does not
 * depend on Minecraft's widget / input-event classes (which changed a lot between 1.21.4, 1.21.11 and 26.x).
 *
 * Layout: floating windows (CRYSTAL, COMBAT, BINDS, MISC). Drag a window by its header to move it, click a
 * window to bring it to the front. Every module is a row: left click toggles it, right click opens / closes
 * its settings (rows marked with "+").
 */
public final class HubUi {
    public interface Gfx {
        void fill(int x1, int y1, int x2, int y2, int argb);

        void gradient(int x1, int y1, int x2, int y2, int topArgb, int bottomArgb);

        void text(String s, int x, int y, int argb);

        int width(String s);
    }

    // ---- Meteor-like theme: dark windows, purple accent ----
    private static final int C_BG_TOP = 0x90000000;
    private static final int C_BG_BOTTOM = 0xA0000000;
    private static final int C_WIN = 0xD0101010;
    private static final int C_BORDER = 0xFF000000;
    private static final int C_HEADER = 0xFF0A0A0A;
    private static final int C_ACCENT = 0xFF913DE2;
    private static final int C_ACCENT_FILL = 0xE0913DE2;
    private static final int C_MOD = 0xB0262626;
    private static final int C_MOD_HOVER = 0xC0343434;
    private static final int C_SUB = 0xE00B0B0B;
    private static final int C_SUB_HOVER = 0xE0181818;
    private static final int C_TEXT = 0xFFFFFFFF;
    private static final int C_TEXT_DIM = 0xFFA0A0A0;
    private static final int C_BOX = 0xFF6A6A6A;
    private static final int C_TRACK = 0xFF3A3A3A;
    private static final int C_KEYBOX = 0xFF2E2E2E;
    private static final int C_TIP_BG = 0xF0101010;

    // ---- layout ----
    private static final int COL_W_MAX = 130;
    private static final int COL_W_MIN = 96;
    private static final int COL_GAP = 8;
    private static final int EDGE = 8;
    private static final int TOP = 12;
    private static final int PAD = 4;
    private static final int HEAD_H = 20;
    private static final int ROW = 16;

    private static final int PLACE_MAX = 4;
    private static final int HIT_MAX = 10;

    // windows
    private static final int W_CRYSTAL = 0;
    private static final int W_PVP = 1;
    private static final int W_KEYS = 2;
    private static final int W_MISC = 3;
    private static final String[] W_TITLE = {"Crystal", "Combat", "Binds", "Misc"};

    // window state is static so the windows stay where you put them when the Hub is reopened
    private static final int[] WX = new int[4];
    private static final int[] WY = new int[4];
    private static final int[] Z = {0, 1, 2, 3}; // back to front
    private static boolean placed = false;

    private final Runnable closeAction;

    // layout rects: {x, y, w, h}
    private final int[][] pan = new int[4][4];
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
    // which window each slider belongs to
    private static final int[] SL_WIN = {W_CRYSTAL, W_CRYSTAL, W_CRYSTAL, W_CRYSTAL, W_CRYSTAL, W_CRYSTAL,
            W_PVP, W_CRYSTAL, W_PVP, W_CRYSTAL, W_CRYSTAL, W_CRYSTAL, W_PVP, W_PVP, W_PVP, W_PVP, W_CRYSTAL};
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
    private int colW = COL_W_MAX, bottomY;
    private int scroll = 0, maxScroll = 0;

    /** Which settings list is expanded (right-click a module): 0 none, 1 Fast Crystal, 2 Auto Anchor, 3 Block ESP, 4 Triggerbot, 5 Inventory Totem, 6 Hitbox, 7 Auto Crystal. */
    private int open = 0;
    // 0 = idle, 1 = waiting for Freecam key, 2 = waiting for Zoom key
    private int listening = 0;
    // -1 = none, otherwise the slider index (see SL_NAME)
    private int dragging = -1;
    // window being dragged by its header, -1 = none
    private int winDrag = -1;
    private int dragDX, dragDY;
    private boolean leftWasDown = true; // true so a click that was already held when the Hub opened is ignored
    private boolean rightWasDown = true;
    private final boolean[] keyWas = new boolean[GLFW.GLFW_KEY_LAST + 1];
    private final boolean[] mouseWas = new boolean[8];

    // module highlight animation (0..1 per module row)
    private final IdentityHashMap<int[], Float> anim = new IdentityHashMap<>();
    private long lastFrame = 0;
    private float frameDt = 0f;

    // tooltip for the hovered module
    private String tip = null;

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
        return HEAD_H + rows * ROW + PAD;
    }

    private void hide(int[] r) {
        set(r, 0, -100, 0, 0);
    }

    // ---- window z-order ----
    private int topWindowAt(int mx, int my) {
        for (int i = Z.length - 1; i >= 0; i--) {
            if (in(pan[Z[i]], mx, my)) return Z[i];
        }
        return -1;
    }

    private static void bringToFront(int w) {
        int idx = 0;
        for (int i = 0; i < Z.length; i++) if (Z[i] == w) idx = i;
        for (int i = idx; i < Z.length - 1; i++) Z[i] = Z[i + 1];
        Z[Z.length - 1] = w;
    }

    private void layout(int sw, int sh) {
        colW = Math.max(COL_W_MIN, Math.min(COL_W_MAX, (sw - EDGE * 2 - COL_GAP * 3) / 4));
        if (!placed) {
            int totalW = colW * 4 + COL_GAP * 3;
            int x0 = sw / 2 - totalW / 2;
            for (int i = 0; i < 4; i++) {
                WX[i] = x0 + i * (colW + COL_GAP);
                WY[i] = TOP;
            }
            placed = true;
        }

        int[] h = {panelH(crystalRows()), panelH(pvpRows()), panelH(2), panelH(miscRows())};
        int bottom = 0;
        for (int i = 0; i < 4; i++) {
            WX[i] = Math.max(0, Math.min(Math.max(0, sw - colW), WX[i]));
            WY[i] = Math.max(0, WY[i]);
            bottom = Math.max(bottom, WY[i] + h[i]);
        }
        maxScroll = Math.max(0, bottom + 24 - sh);
        scroll = Math.max(0, Math.min(maxScroll, scroll));
        bottomY = bottom + 24;
        for (int i = 0; i < 4; i++) set(pan[i], WX[i], WY[i] - scroll, colW, h[i]);

        for (int[] r : rSl) hide(r);
        hide(rAnchorBack);
        hide(rTrigPlayers);
        hide(rAcPlace);
        hide(rAcBreak);
        for (int[] r : rBlocks) hide(r);

        int rw = colW;

        // ---- CRYSTAL ----
        int x = pan[W_CRYSTAL][0];
        int y = pan[W_CRYSTAL][1] + HEAD_H;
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
            int half = (rw - 1) / 2;
            set(rAcPlace, x, y, half, ROW);
            set(rAcBreak, x + half + 1, y, rw - half - 1, ROW);
            y += ROW;
        }
        set(rHopper, x, y, rw, ROW);
        y += ROW;
        if (open == 5) {
            set(rSl[7], x, y, rw, ROW);
            set(rSl[16], x, y + ROW, rw, ROW);
        }

        // ---- COMBAT ----
        x = pan[W_PVP][0];
        y = pan[W_PVP][1] + HEAD_H;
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

        // ---- BINDS ----
        x = pan[W_KEYS][0];
        y = pan[W_KEYS][1] + HEAD_H;
        set(rFreecam, x, y, rw, ROW);
        set(rZoom, x, y + ROW, rw, ROW);

        // ---- MISC ----
        x = pan[W_MISC][0];
        y = pan[W_MISC][1] + HEAD_H;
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

    private boolean sliderHit(int w, int mx, int my) {
        for (int i = 0; i < rSl.length; i++) {
            if (SL_WIN[i] == w && in(rSl[i], mx, my)) {
                dragging = i;
                setSlider(i, mx);
                return true;
            }
        }
        return false;
    }

    private void onClick(int mx, int my, long win) {
        int w = topWindowAt(mx, my);
        if (w < 0) {
            listening = 0; // clicked outside every window: cancel binding
            return;
        }
        bringToFront(w);
        if (w != W_KEYS) listening = 0;
        if (my < pan[w][1] + HEAD_H) { // header: start moving the window
            winDrag = w;
            dragDX = mx - pan[w][0];
            dragDY = my - pan[w][1];
            return;
        }
        switch (w) {
            case W_CRYSTAL -> clickCrystal(mx, my);
            case W_PVP -> clickPvp(mx, my);
            case W_KEYS -> clickKeys(mx, my, win);
            default -> clickMisc(mx, my);
        }
    }

    private void clickCrystal(int mx, int my) {
        if (sliderHit(W_CRYSTAL, mx, my)) return;
        if (in(rFastCrystal, mx, my)) {
            Config.fastCrystal = !Config.fastCrystal;
            toggleAfter(null);
        } else if (in(rFastObsidian, mx, my)) {
            Config.fastObsidian = !Config.fastObsidian;
            toggleAfter(null);
        } else if (in(rAutoAnchor, mx, my)) {
            Config.autoAnchor = !Config.autoAnchor;
            toggleAfter(null);
        } else if (open == 2 && in(rAnchorBack, mx, my)) {
            Config.anchorSwapBack = !Config.anchorSwapBack;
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
        }
    }

    private void clickPvp(int mx, int my) {
        if (sliderHit(W_PVP, mx, my)) return;
        if (in(rTrigger, mx, my)) {
            Config.triggerbot = !Config.triggerbot;
            toggleAfter(null);
        } else if (open == 4 && in(rTrigPlayers, mx, my)) {
            Config.triggerPlayersOnly = !Config.triggerPlayersOnly;
            toggleAfter(null);
        } else if (in(rHitbox, mx, my)) {
            Config.hitbox = !Config.hitbox;
            toggleAfter(null);
        }
    }

    private void clickKeys(int mx, int my, long win) {
        if (in(rFreecam, mx, my)) toggleListening(1, win);
        else if (in(rZoom, mx, my)) toggleListening(2, win);
    }

    private void clickMisc(int mx, int my) {
        for (int i = 0; i < rBlocks.length; i++) {
            if (in(rBlocks[i], mx, my)) {
                BlockEspList.toggle(BlockEspList.ALL[i].key());
                toggleAfter(NastaroptiClient::clearTargets);
                return;
            }
        }
        if (in(rFastExp, mx, my)) {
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
        }
    }

    private void onRightClick(int mx, int my) {
        int w = topWindowAt(mx, my);
        if (w < 0 || my < pan[w][1] + HEAD_H) return;
        int target = 0;
        switch (w) {
            case W_CRYSTAL -> {
                if (in(rFastCrystal, mx, my)) target = 1;
                else if (in(rAutoAnchor, mx, my)) target = 2;
                else if (in(rHopper, mx, my)) target = 5;
                else if (in(rAutoCrystal, mx, my)) target = 7;
            }
            case W_PVP -> {
                if (in(rTrigger, mx, my)) target = 4;
                else if (in(rHitbox, mx, my)) target = 6;
            }
            case W_MISC -> {
                if (in(rBlockEsp, mx, my)) target = 3;
            }
            default -> {
            }
        }
        if (target != 0) {
            open = open == target ? 0 : target;
            dragging = -1;
        }
    }

    private void poll(int mx, int my, int sh) {
        long win = GLFW.glfwGetCurrentContext();
        if (win == 0L) return;

        boolean left = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (left && !leftWasDown) onClick(mx, my, win);
        if (!left) {
            if (dragging >= 0) Config.save();
            dragging = -1;
            winDrag = -1;
        }
        if (left && dragging >= 0) setSlider(dragging, mx);
        if (left && winDrag >= 0) {
            WX[winDrag] = mx - dragDX;
            WY[winDrag] = Math.max(0, my - dragDY + scroll);
        }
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

    // ---- rendering helpers ----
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

    private float animate(int[] r, boolean on) {
        float target = on ? 1f : 0f;
        Float f = anim.get(r);
        float cur = f == null ? target : f;
        float step = frameDt * 7f;
        if (cur < target) cur = Math.min(target, cur + step);
        else if (cur > target) cur = Math.max(target, cur - step);
        anim.put(r, cur);
        return cur;
    }

    /** Window frame: body, centred title, accent line under the header. */
    private void window(Gfx g, int w) {
        int[] p = pan[w];
        g.fill(p[0], p[1], p[0] + p[2], p[1] + p[3], C_WIN);
        g.fill(p[0], p[1], p[0] + p[2], p[1] + HEAD_H, C_HEADER);
        g.fill(p[0], p[1] + HEAD_H - 1, p[0] + p[2], p[1] + HEAD_H, C_ACCENT);
        border(g, p[0], p[1], p[2], p[3], C_BORDER);
        String t = W_TITLE[w];
        g.text(t, p[0] + (p[2] - g.width(t)) / 2, p[1] + (HEAD_H - 8) / 2, C_TEXT);
    }

    /** A module row: accent fill sweeps in when enabled, "+" / "-" shows it has settings. */
    private void module(Gfx g, int[] r, String name, boolean on, boolean enabled, boolean hasSettings, boolean expanded,
                        int mx, int my, String desc) {
        boolean hover = in(r, mx, my);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], hover ? C_MOD_HOVER : C_MOD);
        float a = animate(r, on && enabled);
        if (a > 0.01f) {
            g.fill(r[0], r[1], r[0] + Math.max(1, (int) (r[2] * a)), r[1] + r[3], C_ACCENT_FILL);
        }
        int ty = r[1] + (r[3] - 8) / 2;
        String label = trim(g, name, r[2] - 24);
        g.text(label, r[0] + 5, ty, enabled ? C_TEXT : C_TEXT_DIM);
        if (!enabled) {
            g.text("N/A", r[0] + r[2] - 5 - g.width("N/A"), ty, C_TEXT_DIM);
        } else if (hasSettings) {
            String s = expanded ? "-" : "+";
            g.text(s, r[0] + r[2] - 6 - g.width(s), ty, on ? C_TEXT : C_TEXT_DIM);
        }
        if (hover && desc != null) tip = desc;
    }

    /** Boolean setting: "Name ......... [x]". swatch >= 0 draws a small colour square before the name. */
    private void setBool(Gfx g, int[] r, String name, boolean on, int mx, int my, int swatch) {
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], in(r, mx, my) ? C_SUB_HOVER : C_SUB);
        g.fill(r[0], r[1], r[0] + 1, r[1] + r[3], C_ACCENT);
        int ty = r[1] + (r[3] - 8) / 2;
        int tx = r[0] + 7;
        if (swatch >= 0) {
            g.fill(tx, r[1] + 4, tx + 6, r[1] + r[3] - 4, 0xFF000000 | swatch);
            tx += 10;
        }
        g.text(trim(g, name, r[2] - (tx - r[0]) - 20), tx, ty, C_TEXT);
        int bx = r[0] + r[2] - 14;
        int by = r[1] + (r[3] - 8) / 2;
        border(g, bx, by, 8, 8, C_BOX);
        if (on) g.fill(bx + 2, by + 2, bx + 6, by + 6, C_ACCENT);
    }

    /** Small on/off button (Place / Break). */
    private void chip(Gfx g, int[] r, String name, boolean on, int mx, int my) {
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], in(r, mx, my) ? C_SUB_HOVER : C_SUB);
        int x = r[0] + 2, y = r[1] + 2, w = r[2] - 4, h = r[3] - 4;
        g.fill(x, y, x + w, y + h, on ? C_ACCENT_FILL : C_KEYBOX);
        g.text(name, x + (w - g.width(name)) / 2, r[1] + (r[3] - 8) / 2, on ? C_TEXT : C_TEXT_DIM);
    }

    /** Key bind row: "Freecam ...... [H]". */
    private void keyRow(Gfx g, int[] r, String name, String key, boolean active, int mx, int my) {
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], in(r, mx, my) ? C_MOD_HOVER : C_MOD);
        int ty = r[1] + (r[3] - 8) / 2;
        g.text(name, r[0] + 5, ty, C_TEXT);
        int bw = g.width(key) + 8;
        int bx = r[0] + r[2] - bw - 3;
        g.fill(bx, r[1] + 2, bx + bw, r[1] + r[3] - 2, active ? C_ACCENT_FILL : C_KEYBOX);
        g.text(key, bx + 4, ty, active ? C_TEXT : C_TEXT_DIM);
    }

    private void slider(Gfx g, int i, int mx, int my) {
        int[] r = rSl[i];
        int value = sliderValue(i);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], in(r, mx, my) ? C_SUB_HOVER : C_SUB);
        g.fill(r[0], r[1], r[0] + 1, r[1] + r[3], C_ACCENT);
        double frac = (value - SL_MIN[i]) / (double) (SL_MAX[i] - SL_MIN[i]);
        int tx0 = r[0] + 7, tx1 = r[0] + r[2] - 5;
        int filled = (int) (frac * (tx1 - tx0));
        int ly = r[1] + r[3] - 4;
        g.fill(tx0, ly, tx1, ly + 2, C_TRACK);
        g.fill(tx0, ly, tx0 + filled, ly + 2, C_ACCENT);
        g.fill(tx0 + filled - 1, ly - 1, tx0 + filled + 1, ly + 3, C_TEXT);
        int ty = r[1] + 2;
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
        g.text(trim(g, SL_NAME[i], r[2] - g.width(v) - 18), r[0] + 7, ty, C_TEXT);
        g.text(v, r[0] + r[2] - 5 - g.width(v), ty, C_TEXT_DIM);
    }

    private static String keyLabel(int code, boolean waiting) {
        return waiting ? "..." : Config.keyName(code);
    }

    // ---- windows ----
    private void drawCrystal(Gfx g, int mx, int my) {
        window(g, W_CRYSTAL);
        module(g, rFastCrystal, "Fast Crystal", Config.fastCrystal, true, true, open == 1, mx, my,
                "Adjusts the delay between placing and hitting crystals.");
        if (open == 1) {
            slider(g, 0, mx, my);
            slider(g, 1, mx, my);
        }
        module(g, rFastObsidian, "Fast Obsidian", Config.fastObsidian, true, false, false, mx, my,
                "Places obsidian faster (uses the place delay).");
        module(g, rAutoAnchor, "Auto Anchor", Config.autoAnchor, true, true, open == 2, mx, my,
                "Charges and sets off the respawn anchor you look at.");
        if (open == 2) {
            for (int i = 2; i <= 5; i++) slider(g, i, mx, my);
            setBool(g, rAnchorBack, "Swap back", Config.anchorSwapBack, mx, my, -1);
        }
        module(g, rAutoCrystal, "Auto Crystal", Config.autoCrystal, true, true, open == 7, mx, my,
                "Places and breaks crystals around the nearest player.");
        if (open == 7) {
            for (int i = 9; i <= 11; i++) slider(g, i, mx, my);
            chip(g, rAcPlace, "Place", Config.crystalPlace, mx, my);
            chip(g, rAcBreak, "Break", Config.crystalBreak, mx, my);
        }
        module(g, rHopper, "Inventory Totem", Config.hopperTotem, true, true, open == 5, mx, my,
                "Moves a totem into your offhand from the inventory.");
        if (open == 5) {
            slider(g, 7, mx, my);
            slider(g, 16, mx, my);
        }
    }

    private void drawPvp(Gfx g, int mx, int my) {
        window(g, W_PVP);
        module(g, rTrigger, "Triggerbot", Config.triggerbot, true, true, open == 4, mx, my,
                "Attacks the entity under your crosshair.");
        if (open == 4) {
            setBool(g, rTrigPlayers, "Players only", Config.triggerPlayersOnly, mx, my, -1);
            for (int i : TRIG_SL) slider(g, i, mx, my);
        }
        module(g, rHitbox, "Expand Hitbox", Config.hitbox, true, true, open == 6, mx, my,
                "Enlarges the crosshair pick radius of other entities (client side).");
        if (open == 6) slider(g, 8, mx, my);
    }

    private void drawKeys(Gfx g, int mx, int my) {
        window(g, W_KEYS);
        keyRow(g, rFreecam, "Freecam", keyLabel(Config.freecamKey, listening == 1), listening == 1, mx, my);
        keyRow(g, rZoom, "Zoom", keyLabel(Config.zoomKey, listening == 2), listening == 2, mx, my);
    }

    private void drawMisc(Gfx g, int mx, int my) {
        window(g, W_MISC);
        module(g, rFastExp, "Fast EXP", Config.fastExp, true, false, false, mx, my,
                "Removes the throw cooldown of experience bottles.");
        module(g, rChestEsp, "Chest ESP", Config.chestEsp, true, false, false, mx, my,
                "Highlights chests through walls.");
        module(g, rBlockEsp, "Block ESP", Config.blockEsp, true, true, open == 3, mx, my,
                "Highlights the blocks picked in its settings.");
        if (open == 3) {
            for (int i = 0; i < BlockEspList.ALL.length; i++) {
                BlockEspList.Entry e = BlockEspList.ALL[i];
                setBool(g, rBlocks[i], e.label(), BlockEspList.isOn(e.key()), mx, my, e.color());
            }
        }
        module(g, rMouseTweaks, "Mouse Tweaks", Config.mouseTweaks, MouseTweaksToggle.available(), false, false, mx, my,
                "Turns the bundled Mouse Tweaks mod on or off.");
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
        long now = System.nanoTime();
        lastRender = now;
        frameDt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        if (scrollAcc != 0) {
            scroll -= (int) Math.round(scrollAcc * 24);
            scrollAcc = 0;
        }
        layout(sw, sh);
        poll(mx, my, sh);
        layout(sw, sh); // re-layout in case a click moved a window or opened / closed a settings list

        g.gradient(0, 0, sw, sh, C_BG_TOP, C_BG_BOTTOM);

        tip = null;
        int top = topWindowAt(mx, my);
        for (int i = 0; i < Z.length; i++) {
            int w = Z[i];
            // only the window under the mouse reacts to hover
            int hx = w == top ? mx : -10000;
            int hy = w == top ? my : -10000;
            switch (w) {
                case W_CRYSTAL -> drawCrystal(g, hx, hy);
                case W_PVP -> drawPvp(g, hx, hy);
                case W_KEYS -> drawKeys(g, hx, hy);
                default -> drawMisc(g, hx, hy);
            }
        }

        // hint line at the bottom
        String hint = listening != 0 ? "Press a key  (Esc = cancel, Del = none)"
                : "Drag a header to move  |  Right-click a module for settings  |  Esc = close";
        g.text(hint, sw / 2 - g.width(hint) / 2, sh - 12, listening != 0 ? C_ACCENT : C_TEXT_DIM);

        // module description tooltip
        if (tip != null && winDrag < 0 && dragging < 0) {
            int tw = g.width(tip) + 8;
            int tx = Math.max(2, Math.min(mx + 8, sw - tw - 2));
            int ty = my + 12 + 13 > sh ? my - 18 : my + 12;
            g.fill(tx, ty, tx + tw, ty + 13, C_TIP_BG);
            border(g, tx, ty, tw, 13, C_ACCENT);
            g.text(tip, tx + 4, ty + 3, C_TEXT);
        }

        // scrollbar (only when the windows reach below the screen)
        if (maxScroll > 0) {
            int trackH = sh - 8;
            int thumbH = Math.max(16, (int) (trackH * (double) trackH / bottomY));
            int thumbY = 4 + (int) ((trackH - thumbH) * (scroll / (double) maxScroll));
            int bx = sw - 5;
            g.fill(bx, 4, bx + 3, 4 + trackH, C_TRACK);
            g.fill(bx, thumbY, bx + 3, thumbY + thumbH, C_ACCENT);
        }
    }
}
