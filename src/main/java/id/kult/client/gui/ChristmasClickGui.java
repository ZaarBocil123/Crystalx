package id.kult.client.gui;

import id.kult.client.KultClient;
import id.kult.client.module.Category;
import id.kult.client.module.Module;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ChristmasClickGui extends Screen {
    private static final int PANEL_W = 110;
    private static final int HEADER_H = 18;
    private static final int ROW_H = 15;
    private static final Map<Category, int[]> POSITIONS = new EnumMap<>(Category.class);

    private final Snow snow = new Snow();
    private Category dragging;
    private int dragX, dragY;
    private Module binding;

    public ChristmasClickGui() {
        super(Text.literal(KultClient.NAME));
    }

    @Override
    protected void init() {
        int i = 0;
        for (Category c : Category.values()) {
            POSITIONS.putIfAbsent(c, new int[]{20 + i * (PANEL_W + 12), 40});
            i++;
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // dibiarkan kosong: background digambar sendiri di render()
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fillGradient(0, 0, width, height, 0xB0102418, 0xB0401010);
        snow.render(ctx, width, height, 140, 0xDDFFFFFF);

        ctx.drawCenteredTextWithShadow(textRenderer, "\u2744 " + KultClient.NAME + " \u2744", width / 2, 12, Theme.GOLD);
        ctx.drawCenteredTextWithShadow(textRenderer, "Merry Christmas!", width / 2, 24, Theme.WHITE);

        Module hovered = null;
        for (Category c : Category.values()) {
            int[] p = POSITIONS.get(c);
            int x = p[0], y = p[1];
            List<Module> mods = KultClient.MODULES.byCategory(c);
            int h = HEADER_H + mods.size() * ROW_H + 3;

            ctx.fill(x, y, x + PANEL_W, y + h, Theme.PANEL);
            Theme.candyStripe(ctx, x, y, PANEL_W, 3);
            ctx.fill(x, y + 3, x + PANEL_W, y + HEADER_H, Theme.RED);
            ctx.drawCenteredTextWithShadow(textRenderer, c.getDisplay(), x + PANEL_W / 2, y + 7, Theme.WHITE);

            int ry = y + HEADER_H;
            for (Module m : mods) {
                boolean hov = inside(mouseX, mouseY, x, ry, PANEL_W, ROW_H);
                if (m.isEnabled()) ctx.fill(x + 2, ry + 1, x + PANEL_W - 2, ry + ROW_H - 1, hov ? Theme.GREEN_LIGHT : Theme.GREEN);
                else if (hov) ctx.fill(x + 2, ry + 1, x + PANEL_W - 2, ry + ROW_H - 1, 0x30FFFFFF);

                String label = binding == m ? "Tekan tombol..." : m.getName();
                ctx.drawTextWithShadow(textRenderer, label, x + 6, ry + 4, m.isEnabled() ? Theme.GOLD : Theme.TEXT_OFF);

                if (binding != m && m.getKey() != GLFW.GLFW_KEY_UNKNOWN) {
                    String k = "[" + keyName(m.getKey()) + "]";
                    ctx.drawTextWithShadow(textRenderer, k, x + PANEL_W - 6 - textRenderer.getWidth(k), ry + 4, 0xFF90A4AE);
                }
                if (hov) hovered = m;
                ry += ROW_H;
            }
            ctx.fill(x, y + h - 1, x + PANEL_W, y + h, Theme.GOLD);
        }

        if (hovered != null) {
            String d = hovered.getDescription();
            int w = textRenderer.getWidth(d) + 10;
            int bx = width / 2 - w / 2, by = height - 36;
            ctx.fill(bx, by, bx + w, by + 14, Theme.PANEL);
            ctx.fill(bx, by + 13, bx + w, by + 14, Theme.RED);
            ctx.drawCenteredTextWithShadow(textRenderer, d, width / 2, by + 3, Theme.WHITE);
        }
        ctx.drawCenteredTextWithShadow(textRenderer,
                "Klik kiri: on/off  \u2022  Klik kanan: keybind  \u2022  Drag judul: pindah panel",
                width / 2, height - 14, 0xFF90A4AE);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Category c : Category.values()) {
            int[] p = POSITIONS.get(c);
            if (inside(mx, my, p[0], p[1], PANEL_W, HEADER_H)) {
                if (button == 0) {
                    dragging = c;
                    dragX = (int) mx - p[0];
                    dragY = (int) my - p[1];
                }
                return true;
            }
            int ry = p[1] + HEADER_H;
            for (Module m : KultClient.MODULES.byCategory(c)) {
                if (inside(mx, my, p[0], ry, PANEL_W, ROW_H)) {
                    if (button == 0) m.toggle();
                    else if (button == 1) binding = m;
                    return true;
                }
                ry += ROW_H;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null) {
            int[] p = POSITIONS.get(dragging);
            p[0] = (int) mx - dragX;
            p[1] = (int) my - dragY;
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding != null) {
            if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) binding.setKey(GLFW.GLFW_KEY_UNKNOWN);
            else if (keyCode != GLFW.GLFW_KEY_ESCAPE) binding.setKey(keyCode);
            binding = null;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        KultClient.MODULES.save();
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static String keyName(int key) {
        return InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString().toUpperCase();
    }
}
