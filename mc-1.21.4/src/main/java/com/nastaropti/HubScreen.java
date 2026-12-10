package com.nastaropti;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Thin Screen wrapper; all the UI lives in HubUi. Esc closes it (unless a key bind is being captured, then Esc cancels the bind). */
public class HubScreen extends Screen {
    private final HubUi ui = new HubUi(this::close);

    public HubScreen() {
        super(Text.literal("Nastaropti Hub"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        ui.render(new HubUi.Gfx() {
            @Override
            public void fill(int x1, int y1, int x2, int y2, int argb) {
                context.fill(x1, y1, x2, y2, argb);
            }

            @Override
            public void gradient(int x1, int y1, int x2, int y2, int top, int bottom) {
                context.fillGradient(x1, y1, x2, y2, top, bottom);
            }

            @Override
            public void text(String s, int x, int y, int argb) {
                context.drawText(font, s, x, y, argb, true);
            }

            @Override
            public int width(String s) {
                return font.getWidth(s);
            }
        }, mouseX, mouseY, this.width, this.height);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !ui.isListening();
    }

    @Override
    public void removed() {
        Config.save();
    }
}
