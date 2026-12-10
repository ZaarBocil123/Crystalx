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

    // ---- purple theme ----
    private static final int C_BG_TOP = 0xCC0D0618;
    private static final int C_BG_BOTTOM = 0xCC2A0A4A;
    private static final int C_PANEL = 0xF0150A26;
    private static final int C_BORDER = 0xFF9D4EDD;
    private static final int C_TITLEBAR = 0xFF3C096C;
    private static final int C_TITLE = 0xFFE0AAFF;
    private static final int C_LABEL = 0xFFC77DFF;
    private static final int C_BTN = 0xFF240046;
    private static final int C_BTN_HOVER = 0xFF5A189A;
    private static final int C_BTN_ON = 0xFF7B2CBF;
    private static final int C_BTN_BORDER = 0xFF7B2CBF;
    private static final int C_TEXT = 0xFFF3E8FF;
    private static final int C_TEXT_OFF = 0xFFB794D6;

    // ---- layout ----
    private static final int PANEL_W = 220;
    private static final int PANEL_H = 242;
    private static final int PAD = 10;
    private static final int ROW = 20;
    private static final int BTN_H = 18;
    private static final int KEY_W = 66; // width of the small "toggle key" button next to a toggle

    private static final int PLACE_MAX = 4;
    private static final int HIT_MAX = 10;

    private final Runnable closeAction;

    // layout rects: {x, y, w, h}
    private final int[] rFastCrystal = new int[4];
    private final int[] rPlace = new int[4];
    private final int[] rHit = new int[4];
    private final int[] rFastExp = new int[4];
    private final int[] rChestEsp = new int[4];
    private final int[] rMouseTweaks = new int[4];
    private final int[] rFreecam = new int[4];
    private final int[] rZoom = new int[4];
    private final int[] rFastCrystalKey = new int[4];
    private final int[] rFastExpKey = new int[4];
    private final int[] rChestEspKey = new int[4];
    private final int[] rDone = new int[4];
    private int px, py, miscLabelY, keysLabelY;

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

        int c0 = py + 40;
        int tw = w - KEY_W - 4;
        set(rFastCrystal, x, c0, tw, BTN_H);
        set(rFastCrystalKey, x + tw + 4, c0, KEY_W, BTN_H);
        set(rPlace, x, c0 + ROW, w, BTN_H);
        set(rHit, x, c0 + ROW * 2, w, BTN_H);

        miscLabelY = c0 + ROW * 3 + 4;
        int m0 = miscLabelY + 12;
        set(rFastExp, x, m0, tw, BTN_H);
        set(rFastExpKey, x + tw + 4, m0, KEY_W, BTN_H);
        set(rChestEsp, x, m0 + ROW, tw, BTN_H);
        set(rChestEspKey, x + tw + 4, m0 + ROW, KEY_W, BTN_H);
        set(rMouseTweaks, x, m0 + ROW * 2, w, BTN_H);

        keysLabelY = m0 + ROW * 3 + 4;
        int k0 = keysLabelY + 12;
        int half = (w - 4) / 2;
        set(rFreecam, x, k0, half, BTN_H);
        set(rZoom, x + half + 4, k0, half, BTN_H);
        set(rDone, x, k0 + ROW + 4, w, BTN_H);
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

    private void assign(int code) {
        if (listening == 1) Config.freecamKey = code;
        else if (listening == 2) Config.zoomKey = code;
        else if (listening == 3) Config.fastCrystalKey = code;
        else if (listening == 4) Config.fastExpKey = code;
        else if (listening == 5) Config.chestEspKey = code;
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

    private void toggleListening(int which, long win) {
        if (listening == which) listening = 0;
        else startListening(which, win);
    }

    private void onClick(int mx, int my, long win) {
        if (in(rFastCrystal, mx, my)) {
            Config.fastCrystal = !Config.fastCrystal;
            toggleAfter(null);
        } else if (in(rPlace, mx, my)) {
            dragging = 0;
            setSlider(0, mx);
        } else if (in(rHit, mx, my)) {
            dragging = 1;
            setSlider(1, mx);
        } else if (in(rFastExp, mx, my)) {
            Config.fastExp = !Config.fastExp;
            toggleAfter(null);
        } else if (in(rChestEsp, mx, my)) {
            Config.chestEsp = !Config.chestEsp;
            toggleAfter(NastaroptiClient::clearTargets);
        } else if (in(rMouseTweaks, mx, my)) {
            if (MouseTweaksToggle.available()) {
                Config.mouseTweaks = !Config.mouseTweaks;
                toggleAfter(MouseTweaksToggle::apply);
            }
        } else if (in(rFreecam, mx, my)) {
            if (listening == 1) listening = 0;
            else startListening(1, win);
        } else if (in(rZoom, mx, my)) {
            if (listening == 2) listening = 0;
            else startListening(2, win);
        } else if (in(rFastCrystalKey, mx, my)) {
            toggleListening(3, win);
        } else if (in(rFastExpKey, mx, my)) {
            toggleListening(4, win);
        } else if (in(rChestEspKey, mx, my)) {
            toggleListening(5, win);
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

    private void button(Gfx g, int[] r, String text, boolean on, boolean plain, int mx, int my) {
        boolean hover = in(r, mx, my);
        int fill = hover ? C_BTN_HOVER : (on ? C_BTN_ON : C_BTN);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], fill);
        border(g, r[0], r[1], r[2], r[3], on ? C_BORDER : C_BTN_BORDER);
        String s = trim(g, text, r[2] - 6);
        int color = (on || plain || hover) ? C_TEXT : C_TEXT_OFF;
        g.text(s, r[0] + (r[2] - g.width(s)) / 2, r[1] + (r[3] - 8) / 2, color);
    }

    private void slider(Gfx g, int[] r, String name, int value, int max, int mx, int my) {
        boolean hover = in(r, mx, my);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], hover ? C_BTN_HOVER : C_BTN);
        int filled = (int) ((value / (double) max) * (r[2] - 2));
        g.fill(r[0] + 1, r[1] + 1, r[0] + 1 + filled, r[1] + r[3] - 1, C_BTN_ON);
        border(g, r[0], r[1], r[2], r[3], C_BTN_BORDER);
        String s = name + ": " + value + (value == 1 ? " tick" : " ticks") + (value == 0 ? " (instant)" : "");
        g.text(s, r[0] + (r[2] - g.width(s)) / 2, r[1] + (r[3] - 8) / 2, C_TEXT);
    }

    private static String onOff(String name, boolean on) {
        return name + ": " + (on ? "ON" : "OFF");
    }

    private String keyOnly(int code, boolean waiting) {
        return "[" + (waiting ? "..." : Config.keyName(code)) + "]";
    }

    private String bind(String name, int code, boolean waiting) {
        return name + ": " + (waiting ? "..." : Config.keyName(code));
    }

    public void render(Gfx g, int mx, int my, int sw, int sh) {
        layout(sw, sh);
        poll(mx, my);

        g.gradient(0, 0, sw, sh, C_BG_TOP, C_BG_BOTTOM);
        g.fill(px, py, px + PANEL_W, py + PANEL_H, C_PANEL);
        g.fill(px, py, px + PANEL_W, py + 20, C_TITLEBAR);
        border(g, px, py, PANEL_W, PANEL_H, C_BORDER);
        g.fill(px, py + 20, px + PANEL_W, py + 21, C_BORDER);

        String title = "Nastaropti Hub";
        g.text(title, sw / 2 - g.width(title) / 2, py + 6, C_TITLE);

        int x = px + PAD;
        g.text("CRYSTAL", x, py + 28, C_LABEL);
        g.text("MISC", x, miscLabelY, C_LABEL);
        g.text(listening != 0 ? "KEYS  (press a key, Esc = cancel, Del = none)" : "KEYS  (toggle keys: [..] next to each option)", x, keysLabelY, C_LABEL);

        button(g, rFastCrystal, onOff("Fast Crystal", Config.fastCrystal), Config.fastCrystal, false, mx, my);
        slider(g, rPlace, "Place delay", Config.placeDelay, PLACE_MAX, mx, my);
        slider(g, rHit, "Hit delay", Config.hitDelay, HIT_MAX, mx, my);
        button(g, rFastCrystalKey, keyOnly(Config.fastCrystalKey, listening == 3), false, true, mx, my);
        button(g, rFastExpKey, keyOnly(Config.fastExpKey, listening == 4), false, true, mx, my);
        button(g, rChestEspKey, keyOnly(Config.chestEspKey, listening == 5), false, true, mx, my);
        button(g, rFastExp, onOff("Fast EXP", Config.fastExp), Config.fastExp, false, mx, my);
        button(g, rChestEsp, onOff("Chest ESP", Config.chestEsp), Config.chestEsp, false, mx, my);
        if (MouseTweaksToggle.available()) {
            button(g, rMouseTweaks, onOff("Mouse Tweaks", Config.mouseTweaks), Config.mouseTweaks, false, mx, my);
        } else {
            button(g, rMouseTweaks, "Mouse Tweaks: N/A", false, false, mx, my);
        }
        button(g, rFreecam, bind("Freecam", Config.freecamKey, listening == 1), false, true, mx, my);
        button(g, rZoom, bind("Zoom", Config.zoomKey, listening == 2), false, true, mx, my);
        button(g, rDone, "Done", false, true, mx, my);
    }
}
