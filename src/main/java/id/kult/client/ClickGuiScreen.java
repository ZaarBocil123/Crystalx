package id.kult.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.Random;

public class ClickGuiScreen extends Screen {
    private static final int PW = 200, HEAD = 24, ROW = 24;
    private final float[][] flakes = new float[90][3];
    private final Random rnd = new Random();

    public ClickGuiScreen() { super(Text.literal("KultClient")); }

    @Override
    protected void init() {
        for (float[] f : flakes) { f[0] = rnd.nextFloat() * width; f[1] = rnd.nextFloat() * height; f[2] = 0.3f + rnd.nextFloat(); }
    }

    private int px() { return width / 2 - PW / 2; }
    private int py() { return height / 2 - (HEAD + KultClient.MODULES.size() * ROW + 18) / 2; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);

        if (KultClient.SNOW.enabled) {
            for (float[] f : flakes) {
                f[1] += f[2]; f[0] += (float) Math.sin(f[1] / 20f) * 0.3f;
                if (f[1] > height) { f[1] = -2; f[0] = rnd.nextFloat() * width; }
                int s = f[2] > 0.9f ? 2 : 1;
                ctx.fill((int) f[0], (int) f[1], (int) f[0] + s, (int) f[1] + s, 0xDDFFFFFF);
            }
        }

        int x = px(), y = py(), h = HEAD + KultClient.MODULES.size() * ROW + 18;
        ctx.fill(x - 1, y - 1, x + PW + 1, y + h + 1, 0xFFFFC107);          // bingkai emas
        ctx.fill(x, y, x + PW, y + h, 0xF0102A1A);                          // panel hijau tua
        ctx.fill(x, y, x + PW, y + HEAD, 0xFFC62828);                       // header merah
        for (int i = 0; i < PW; i += 8) ctx.fill(x + i, y + HEAD - 2, x + i + 4, y + HEAD, 0xFFFFFFFF); // garis permen
        ctx.drawCenteredTextWithShadow(textRenderer, "❄ KultClient ❄", x + PW / 2, y + 8, 0xFFFFFFFF);

        int ry = y + HEAD + 2;
        for (Module m : KultClient.MODULES) {
            boolean hover = mx >= x + 4 && mx < x + PW - 4 && my >= ry && my < ry + ROW - 2;
            int bg = m.enabled ? (hover ? 0xFF388E3C : 0xFF2E7D32) : (hover ? 0xFF37474F : 0xFF263238);
            ctx.fill(x + 4, ry, x + PW - 4, ry + ROW - 2, bg);
            ctx.drawTextWithShadow(textRenderer, m.name, x + 10, ry + 3, 0xFFFFFFFF);
            ctx.drawText(textRenderer, m.description, x + 10, ry + 12, 0xFFB0BEC5, false);
            String st = m.enabled ? "ON" : "OFF";
            ctx.drawTextWithShadow(textRenderer, st, x + PW - 10 - textRenderer.getWidth(st), ry + 7,
                    m.enabled ? 0xFFFFC107 : 0xFFEF5350);
            ry += ROW;
        }
        ctx.drawCenteredTextWithShadow(textRenderer, "Selamat Natal!", x + PW / 2, ry + 3, 0xFFFFC107);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = px(), ry = py() + HEAD + 2;
        for (Module m : KultClient.MODULES) {
            if (button == 0 && mx >= x + 4 && mx < x + PW - 4 && my >= ry && my < ry + ROW - 2) { m.toggle(); return true; }
            ry += ROW;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean shouldPause() { return false; }
}
