package id.kult.client.module.modules;

import id.kult.client.gui.Theme;
import id.kult.client.module.Category;
import id.kult.client.module.Module;
import net.minecraft.client.gui.DrawContext;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class ChristmasCountdown extends Module {
    public ChristmasCountdown() {
        super("Countdown", "Hitung mundur hari menuju Natal", Category.CHRISTMAS, true);
    }

    @Override
    public void onRender(DrawContext ctx) {
        LocalDate today = LocalDate.now();
        LocalDate xmas = LocalDate.of(today.getYear(), 12, 25);
        if (today.isAfter(xmas)) xmas = xmas.plusYears(1);
        long days = ChronoUnit.DAYS.between(today, xmas);
        String text = days == 0 ? "\u2605 Selamat Natal! \u2605" : days + " hari lagi menuju Natal";
        ctx.drawTextWithShadow(mc.textRenderer, text, 6, 24, days == 0 ? Theme.GOLD : Theme.GREEN_LIGHT);
    }
}
