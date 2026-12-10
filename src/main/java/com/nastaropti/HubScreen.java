package com.nastaropti;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public class HubScreen extends Screen {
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
    private static final int PANEL_H = 222;
    private static final int PAD = 10;
    private static final int ROW = 20;
    private static final int BTN_H = 18;

    private int px, py;

    public HubScreen() {
        super(Text.literal("Nastaropti Hub"));
    }

    private static Text onOff(String name, boolean on) {
        return Text.literal(name + ": " + (on ? "ON" : "OFF"));
    }

    private void toggle(int x, int y, int w, String name, BooleanSupplier get, Consumer<Boolean> set, Runnable after) {
        this.addDrawableChild(new HubButton(x, y, w, BTN_H, onOff(name, get.getAsBoolean()), get, b -> {
            set.accept(!get.getAsBoolean());
            Config.save();
            if (after != null) after.run();
            b.setMessage(onOff(name, get.getAsBoolean()));
        }));
    }

    @Override
    protected void init() {
        px = this.width / 2 - PANEL_W / 2;
        py = Math.max(4, this.height / 2 - PANEL_H / 2);
        int x = px + PAD;
        int w = PANEL_W - PAD * 2;

        int y = py + 28 + 12; // title bar + section label

        // Crystal section
        toggle(x, y, w, "Fast Crystal", () -> Config.fastCrystal, v -> Config.fastCrystal = v, null);
        this.addDrawableChild(new HubSlider(x, y + ROW, w, BTN_H, "Place delay", Config.placeDelay, 4,
                v -> Config.placeDelay = v));
        this.addDrawableChild(new HubSlider(x, y + ROW * 2, w, BTN_H, "Hit delay", Config.hitDelay, 10,
                v -> Config.hitDelay = v));
        toggle(x, y + ROW * 3, w, "Crystal Optimizer", () -> Config.crystalOptimizer, v -> Config.crystalOptimizer = v, null);
        toggle(x, y + ROW * 4, w, "Dtap Optimizer", () -> Config.dtapOptimizer, v -> Config.dtapOptimizer = v, null);

        // Misc section
        int y2 = y + ROW * 5 + 4 + 12;
        toggle(x, y2, w, "Fast EXP", () -> Config.fastExp, v -> Config.fastExp = v, null);
        toggle(x, y2 + ROW, w, "Chest ESP", () -> Config.chestEsp, v -> Config.chestEsp = v, NastaroptiClient::clearTargets);

        this.addDrawableChild(new HubButton(x, y2 + ROW * 2 + 4, w, BTN_H, Text.literal("Done"), null, b -> this.close()));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fillGradient(0, 0, this.width, this.height, C_BG_TOP, C_BG_BOTTOM);
        context.fill(px, py, px + PANEL_W, py + PANEL_H, C_PANEL);
        context.fill(px, py, px + PANEL_W, py + 20, C_TITLEBAR);
        context.drawBorder(px, py, PANEL_W, PANEL_H, C_BORDER);
        context.fill(px, py + 20, px + PANEL_W, py + 21, C_BORDER);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int cx = this.width / 2;
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, py + 6, C_TITLE);

        int x = px + PAD;
        int y = py + 28;
        context.drawTextWithShadow(this.textRenderer, "CRYSTAL", x, y, C_LABEL);
        context.drawTextWithShadow(this.textRenderer, "MISC", x, y + 12 + ROW * 5 + 4, C_LABEL);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        Config.save();
    }

    // ---- themed widgets ----
    private static class HubButton extends ButtonWidget {
        private final BooleanSupplier state; // null = plain button

        HubButton(int x, int y, int w, int h, Text msg, BooleanSupplier state, PressAction action) {
            super(x, y, w, h, msg, action, DEFAULT_NARRATION_SUPPLIER);
            this.state = state;
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            boolean on = state != null && state.getAsBoolean();
            int fill = this.isHovered() ? C_BTN_HOVER : (on ? C_BTN_ON : C_BTN);
            ctx.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), fill);
            ctx.drawBorder(getX(), getY(), getWidth(), getHeight(), on ? C_BORDER : C_BTN_BORDER);
            var tr = MinecraftClient.getInstance().textRenderer;
            int color = (on || state == null || this.isHovered()) ? C_TEXT : C_TEXT_OFF;
            ctx.drawCenteredTextWithShadow(tr, getMessage(), getX() + getWidth() / 2,
                    getY() + (getHeight() - 8) / 2, color);
        }
    }

    private static class HubSlider extends SliderWidget {
        private final String name;
        private final int max;
        private final IntConsumer setter;

        HubSlider(int x, int y, int w, int h, String name, int value, int max, IntConsumer setter) {
            super(x, y, w, h, Text.empty(), (double) value / max);
            this.name = name;
            this.max = max;
            this.setter = setter;
            this.updateMessage();
        }

        private int current() {
            return (int) Math.round(this.value * this.max);
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            ctx.fill(x, y, x + w, y + h, this.isHovered() ? C_BTN_HOVER : C_BTN);
            int filled = (int) (this.value * (w - 2));
            ctx.fill(x + 1, y + 1, x + 1 + filled, y + h - 1, C_BTN_ON);
            ctx.drawBorder(x, y, w, h, C_BTN_BORDER);
            var tr = MinecraftClient.getInstance().textRenderer;
            ctx.drawCenteredTextWithShadow(tr, getMessage(), x + w / 2, y + (h - 8) / 2, C_TEXT);
        }

        @Override
        protected void updateMessage() {
            int v = current();
            this.setMessage(Text.literal(name + ": " + v + (v == 1 ? " tick" : " ticks") + (v == 0 ? " (instant)" : "")));
        }

        @Override
        protected void applyValue() {
            setter.accept(current());
        }
    }
}
