package id.kult.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

public class Hud {
    static final int RED = 0xFFE53935, WHITE = 0xFFFFFFFF, GREEN = 0xFF43A047, GOLD = 0xFFFFC107, ICE = 0xFFB3E5FC;

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!KultClient.HUD.enabled || mc.options.hudHidden || mc.player == null) return;
        TextRenderer tr = mc.textRenderer;

        String name = "KultClient";
        String info = mc.getCurrentFps() + " FPS  "
                + (int) mc.player.getX() + " " + (int) mc.player.getY() + " " + (int) mc.player.getZ();
        int w = Math.max(tr.getWidth("❄ " + name), tr.getWidth(info)) + 8;

        ctx.fill(4, 4, 4 + w, 30, 0xA0101810);
        ctx.fill(4, 4, 4 + w, 6, RED);
        ctx.fill(4, 29, 4 + w, 30, GREEN);

        // Judul gaya permen tongkat Natal: huruf merah-putih bergantian
        int x = 8;
        ctx.drawText(tr, "❄", x, 9, ICE, true);
        x += tr.getWidth("❄ ");
        for (int i = 0; i < name.length(); i++) {
            String c = String.valueOf(name.charAt(i));
            ctx.drawText(tr, c, x, 9, i % 2 == 0 ? RED : WHITE, true);
            x += tr.getWidth(c);
        }
        ctx.drawText(tr, info, 8, 19, GOLD, true);

        // Daftar modul aktif di kanan atas
        int y = 4, sw = ctx.getScaledWindowWidth();
        for (Module m : KultClient.MODULES) {
            if (!m.enabled || m == KultClient.HUD) continue;
            int mw = tr.getWidth(m.name);
            ctx.fill(sw - mw - 8, y, sw - 4, y + 11, 0x90000000);
            ctx.fill(sw - 4, y, sw - 2, y + 11, y / 11 % 2 == 0 ? RED : GREEN);
            ctx.drawText(tr, m.name, sw - mw - 6, y + 2, WHITE, true);
            y += 11;
        }
    }
}
