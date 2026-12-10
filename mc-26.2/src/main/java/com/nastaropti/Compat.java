package com.nastaropti;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class Compat {
    private Compat() {}

    static void openScreen(Minecraft mc, Screen screen) {
        mc.setScreenAndShow(screen);
    }
}
