package id.kult.client.module.modules;

import id.kult.client.gui.Theme;
import id.kult.client.module.Category;
import id.kult.client.module.Module;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

public class InfoHud extends Module {
    public InfoHud() {
        super("InfoHUD", "FPS, koordinat, dan ping di kiri bawah", Category.HUD, true);
    }

    @Override
    public void onRender(DrawContext ctx) {
        TextRenderer tr = mc.textRenderer;
        int ping = 0;
        if (mc.getNetworkHandler() != null) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (e != null) ping = e.getLatency();
        }
        String[] lines = {
                "FPS: " + mc.getCurrentFps(),
                "XYZ: " + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ(),
                "Ping: " + ping + "ms"
        };
        int y = mc.getWindow().getScaledHeight() - 4 - lines.length * 10;
        for (int i = 0; i < lines.length; i++) {
            ctx.drawTextWithShadow(tr, lines[i], 4, y + i * 10, i % 2 == 0 ? Theme.WHITE : Theme.GOLD);
        }
    }
}
