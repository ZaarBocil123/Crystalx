package com.nastaropti;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Thin Screen wrapper; all the UI lives in HubUi. Esc closes it (unless a key bind is being captured, then Esc cancels the bind). */
public class HubScreen extends Screen {
    private final HubUi ui = new HubUi(this::onClose);

    public HubScreen() {
        super(Component.literal("Nastaropti Hub"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        Font font = Minecraft.getInstance().font;
        ui.render(new HubUi.Gfx() {
            @Override
            public void fill(int x1, int y1, int x2, int y2, int argb) {
                graphics.fill(x1, y1, x2, y2, argb);
            }

            @Override
            public void gradient(int x1, int y1, int x2, int y2, int top, int bottom) {
                graphics.fillGradient(x1, y1, x2, y2, top, bottom);
            }

            @Override
            public void text(String s, int x, int y, int argb) {
                graphics.text(font, s, x, y, argb, true);
            }

            @Override
            public int width(String s) {
                return font.width(s);
            }
        }, mouseX, mouseY, this.width, this.height);
    }

    public boolean isPauseScreen() {
        return false;
    }

    public boolean shouldCloseOnEsc() {
        return !ui.isListening();
    }

    public void removed() {
        Config.save();
    }
}
