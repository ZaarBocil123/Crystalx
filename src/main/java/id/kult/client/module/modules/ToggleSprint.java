package id.kult.client.module.modules;

import id.kult.client.module.Category;
import id.kult.client.module.Module;

public class ToggleSprint extends Module {
    public ToggleSprint() {
        super("ToggleSprint", "Lari otomatis tanpa menahan tombol sprint", Category.MOVEMENT, false);
    }

    @Override
    public void onTick() {
        mc.options.sprintKey.setPressed(true);
    }

    @Override
    public void onDisable() {
        mc.options.sprintKey.setPressed(false);
    }
}
