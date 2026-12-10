package id.kult.client.module.modules;

import id.kult.client.gui.Theme;
import id.kult.client.module.Category;
import id.kult.client.module.Module;
import net.minecraft.client.gui.DrawContext;

public class Keystrokes extends Module {
    private static final int S = 18;

    public Keystrokes() {
        super("Keystrokes", "Menampilkan tombol WASD dan klik mouse", Category.HUD, false);
    }

    @Override
    public void onRender(DrawContext ctx) {
        int x = 4, y = 38;
        key(ctx, "W", x + S + 2, y, S, mc.options.forwardKey.isPressed());
        key(ctx, "A", x, y + S + 2, S, mc.options.leftKey.isPressed());
        key(ctx, "S", x + S + 2, y + S + 2, S, mc.options.backKey.isPressed());
        key(ctx, "D", x + (S + 2) * 2, y + S + 2, S, mc.options.rightKey.isPressed());
        int half = (S * 3 + 4 - 2) / 2;
        key(ctx, "LMB", x, y + (S + 2) * 2, half, mc.options.attackKey.isPressed());
        key(ctx, "RMB", x + half + 2, y + (S + 2) * 2, half, mc.options.useKey.isPressed());
    }

    private void key(DrawContext ctx, String label, int x, int y, int w, boolean pressed) {
        ctx.fill(x, y, x + w, y + S, pressed ? Theme.RED : Theme.PANEL);
        ctx.fill(x, y + S - 1, x + w, y + S, pressed ? Theme.GOLD : Theme.GREEN);
        ctx.drawCenteredTextWithShadow(mc.textRenderer, label, x + w / 2, y + 5, pressed ? Theme.GOLD : Theme.WHITE);
    }
}
