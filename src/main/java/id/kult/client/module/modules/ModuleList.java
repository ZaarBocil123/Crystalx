package id.kult.client.module.modules;

import id.kult.client.KultClient;
import id.kult.client.gui.Theme;
import id.kult.client.module.Category;
import id.kult.client.module.Module;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.Comparator;
import java.util.List;

public class ModuleList extends Module {
    public ModuleList() {
        super("ModuleList", "Daftar modul aktif di kanan atas", Category.HUD, true);
    }

    @Override
    public void onRender(DrawContext ctx) {
        TextRenderer tr = mc.textRenderer;
        List<Module> active = KultClient.MODULES.getModules().stream()
                .filter(Module::isEnabled)
                .filter(m -> m.getCategory() != Category.HUD)
                .sorted(Comparator.comparingInt((Module m) -> tr.getWidth(m.getName())).reversed())
                .toList();

        int sw = mc.getWindow().getScaledWidth();
        int y = 4;
        int i = 0;
        for (Module m : active) {
            int w = tr.getWidth(m.getName());
            int x = sw - w - 8;
            int color = Theme.festive(i);
            ctx.fill(x - 3, y, sw - 2, y + 11, Theme.PANEL);
            ctx.fill(sw - 4, y, sw - 2, y + 11, color);
            ctx.drawTextWithShadow(tr, m.getName(), x, y + 2, color);
            y += 11;
            i++;
        }
    }
}
