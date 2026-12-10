package com.nastaropti;

import org.lwjgl.glfw.GLFW;

/**
 * The Hub, drawn and driven entirely by this class. It only needs a tiny drawing interface (Gfx) and polls
 * the mouse/keyboard through GLFW, so it does not depend on Minecraft's widget / input-event classes
 * (which changed a lot between 1.21.4, 1.21.11 and 26.x).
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
    private static final int KEY_W = 64;
    private static final int PANEL_H = HEAD_H + 6
            + 2 * (SEC_H + 3 * ROW + GAP)   // CRYSTAL + MISC
            + (SEC_H + ROW + GAP)           // KEYS
            + BTN_H + PAD;                  // Done

    private static final int PLACE_MAX = 4;
    private static final int HIT_MAX = 10;

    private final Runnable closeAction;

    // layout rects: {x, y, w, h}
    private final int[] rFastCrystal = new int[4];
    private final int[] rFastCrystalKey = new int[4];
    private final int[] rPlace = new int[4];
    private final int[] rHit = new int[4];
    private final int[] rFastExp = new int[4];
    private final int[] rFastExpKey = new int[4];
    private final int[] rChestEsp = new int[4];
    private final int[] rChestEspKey = new int[4];
    private final int[] rMouseTweaks = new int[4];
    private final int[] rMouseTweaksKey = new int[4];
    private final int[] rFreecam = new int[4];
    private final int[] rZoom = new int[4];
    private final int[] rDone = new int[4];
    private int px, py, yCrystal, yMisc, yKeys;

    // 0 = idle, 1 = Freecam, 2 = Zoom, 3 = Fast Crystal, 4 = Fast EXP, 5 = Chest ESP (waiting for a key)
    private int listening = 0;
    // -1 = none, 0 = place slider, 1 = hit slider
    private int dragging = -1;
    private boolean leftWasDown = true; // true so a click that was already held when the Hub opened is ignored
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

    private void layout(int sw, int sh) {
        px = sw / 2 - PANEL_W / 2;
        py = Math.max(4, sh / 2 - PANEL_H / 2);
        int x = px + PAD;
        int w = PANEL_W - PAD * 2;
        int tw = w - KEY_W - 4;

        int y = py + HEAD_H + 6;

        // CRYSTAL
        yCrystal = y;
        y += SEC_H;
        set(rFastCrystal, x, y, tw, BTN_H);
        set(rFastCrystalKey, x + tw + 4, y, KEY_W, BTN_H);
        set(rPlace, x, y + ROW, w, BTN_H);
        set(rHit, x, y + ROW * 2, w, BTN_H);
        y += ROW * 3 + GAP;

        // MISC
        yMisc = y;
        y += SEC_H;
        set(rFastExp, x, y, tw, BTN_H);
        set(rFastExpKey, x + tw + 4, y, KEY_W, BTN_H);
        set(rChestEsp, x, y + ROW, tw, BTN_H);
        set(rChestEspKey, x + tw + 4, y + ROW, KEY_W, BTN_H);
        set(rMouseTweaks, x, y + ROW * 2, tw, BTN_H);
        set(rMouseTweaksKey, x + tw + 4, y + ROW * 2, KEY_W, BTN_H);
        y += ROW * 3 + GAP;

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
        else if (listening == 3) Config.fastCrystalKey = code;
        else if (listening == 4) Config.fastExpKey = code;
        else if (listening == 5) Config.chestEspKey = code;
        else if (listening == 6) Config.mouseTweaksKey = code;
        Config.save();
        listening = 0;
    }

    private static void toggleAfter(Runnable r) {
        Config.save();
        if (r != null) r.run();
    }

    private void setSlider(int which, int mx) {
        int[] r = which == 0 ? rPlace : rHit;
        int max = which == 0 ? PLACE_MAX : HIT_MAX;
        double t = (mx - r[0]) / (double) r[2];
        int v = (int) Math.round(Math.max(0.0, Math.min(1.0, t)) * max);
        if (which == 0) Config.placeDelay = v;
        else Config.hitDelay = v;
    }

    private void onClick(int mx, int my, long win) {
        if (in(rFastCrystal, mx, my)) {
            Config.fastCrystal = !Config.fastCrystal;
            toggleAfter(null);
        } else if (in(rFastCrystalKey, mx, my)) {
            toggleListening(3, win);
        } else if (in(rPlace, mx, my)) {
            dragging = 0;
            setSlider(0, mx);
        } else if (in(rHit, mx, my)) {
            dragging = 1;
            setSlider(1, mx);
        } else if (in(rFastExp, mx, my)) {
            Config.fastExp = !Config.fastExp;
            toggleAfter(null);
        } else if (in(rFastExpKey, mx, my)) {
            toggleListening(4, win);
        } else if (in(rChestEsp, mx, my)) {
            Config.chestEsp = !Config.chestEsp;
            toggleAfter(NastaroptiClient::clearTargets);
        } else if (in(rChestEspKey, mx, my)) {
            toggleListening(5, win);
        } else if (in(rMouseTweaks, mx, my)) {
            Config.mouseTweaks = !Config.mouseTweaks;
            toggleAfter(MouseTweaksToggle::apply);
        } else if (in(rMouseTweaksKey, mx, my)) {
            toggleListening(6, win);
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

    /** Small centered button (key binds, Done). */
    private void plain(Gfx g, int[] r, String text, boolean active, int mx, int my) {
        box(g, r, false, in(r, mx, my));
        if (active) border(g, r[0], r[1], r[2], r[3], C_ACCENT);
        String s = trim(g, text, r[2] - 6);
        g.text(s, r[0] + (r[2] - g.width(s)) / 2, r[1] + (r[3] - 8) / 2, active ? C_ACCENT : C_TEXT);
    }

    private void slider(Gfx g, int[] r, String name, int value, int max, int mx, int my) {
        boolean hover = in(r, mx, my);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], hover ? C_BTN_HOVER : C_BTN);
        int filled = (int) ((value / (double) max) * (r[2] - 2));
        g.fill(r[0] + 1, r[1] + 1, r[0] + 1 + filled, r[1] + r[3] - 1, C_SLIDER);
        border(g, r[0], r[1], r[2], r[3], C_BTN_BORDER);
        int ty = r[1] + (r[3] - 8) / 2;
        g.text(name, r[0] + 8, ty, C_TEXT);
        String v = value == 0 ? "instant" : value + (value == 1 ? " tick" : " ticks");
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

    public void render(Gfx g, int mx, int my, int sw, int sh) {
        layout(sw, sh);
        poll(mx, my);

        g.gradient(0, 0, sw, sh, C_BG_TOP, C_BG_BOTTOM);
        g.fill(px, py, px + PANEL_W, py + PANEL_H, C_PANEL);
        g.fill(px, py, px + PANEL_W, py + HEAD_H, C_TITLEBAR);
        g.fill(px, py + HEAD_H, px + PANEL_W, py + HEAD_H + 1, C_DIV);
        border(g, px, py, PANEL_W, PANEL_H, C_BORDER);

        String title = "Nastaropti Hub";
        g.text(title, px + PANEL_W / 2 - g.width(title) / 2, py + (HEAD_H - 8) / 2, C_TITLE);

        section(g, "CRYSTAL", yCrystal);
        toggle(g, rFastCrystal, "Fast Crystal", Config.fastCrystal, true, mx, my);
        plain(g, rFastCrystalKey, keyLabel(Config.fastCrystalKey, listening == 3), listening == 3, mx, my);
        slider(g, rPlace, "Place delay", Config.placeDelay, PLACE_MAX, mx, my);
        slider(g, rHit, "Hit delay", Config.hitDelay, HIT_MAX, mx, my);

        section(g, "MISC", yMisc);
        toggle(g, rFastExp, "Fast EXP", Config.fastExp, true, mx, my);
        plain(g, rFastExpKey, keyLabel(Config.fastExpKey, listening == 4), listening == 4, mx, my);
        toggle(g, rChestEsp, "Chest ESP", Config.chestEsp, true, mx, my);
        plain(g, rChestEspKey, keyLabel(Config.chestEspKey, listening == 5), listening == 5, mx, my);
        toggle(g, rMouseTweaks, "Mouse Tweaks", Config.mouseTweaks, MouseTweaksToggle.available(), mx, my);
        plain(g, rMouseTweaksKey, keyLabel(Config.mouseTweaksKey, listening == 6), listening == 6, mx, my);

        section(g, listening != 0 ? "KEYS  -  press a key (Esc = cancel, Del = none)" : "KEYS", yKeys);
        plain(g, rFreecam, "Freecam " + keyLabel(Config.freecamKey, listening == 1), listening == 1, mx, my);
        plain(g, rZoom, "Zoom " + keyLabel(Config.zoomKey, listening == 2), listening == 2, mx, my);

        plain(g, rDone, "Done", false, mx, my);
    }
}
