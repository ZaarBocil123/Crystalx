package id.kult.client.module.modules;

import id.kult.client.gui.Snow;
import id.kult.client.module.Category;
import id.kult.client.module.Module;
import net.minecraft.client.gui.DrawContext;

public class Snowfall extends Module {
    private final Snow snow = new Snow();

    public Snowfall() {
        super("Snowfall", "Salju turun di layar saat bermain", Category.CHRISTMAS, true);
    }

    @Override
    public void onRender(DrawContext ctx) {
        snow.render(ctx, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), 60, 0x99FFFFFF);
    }
}
