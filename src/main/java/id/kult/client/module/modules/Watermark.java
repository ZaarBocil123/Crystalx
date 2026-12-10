package id.kult.client.module.modules;

import id.kult.client.KultClient;
import id.kult.client.gui.Theme;
import id.kult.client.module.Category;
import id.kult.client.module.Module;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

public class Watermark extends Module {
    public Watermark() {
        super("Watermark", "Logo KultClient di pojok kiri atas", Category.HUD, true);
    }

    @Override
    public void onRender(DrawContext ctx) {
        TextRenderer tr = mc.textRenderer;
        String name = "\u2744 " + KultClient.NAME;
        String info = "  " + mc.getCurrentFps() + " FPS";
        int w = tr.getWidth(name) + tr.getWidth(info) + 10;
        ctx.fill(4, 4, 4 + w, 20, Theme.PANEL);
        Theme.candyStripe(ctx, 4, 4, w, 2);
        ctx.drawTextWithShadow(tr, name, 9, 9, Theme.GOLD);
        ctx.drawTextWithShadow(tr, info, 9 + tr.getWidth(name), 9, Theme.WHITE);
    }
}
