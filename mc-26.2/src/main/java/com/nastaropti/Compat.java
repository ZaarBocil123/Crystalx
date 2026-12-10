package com.nastaropti;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class Compat {
    private Compat() {}

    static void openScreen(Minecraft mc, Screen screen) {
        mc.setScreenAndShow(screen);
    }

    /**
     * Action-bar message. In 26.2 the overlay message moved from Gui to Gui.hud and player.displayClientMessage
     * is gone, so this looks the method up by reflection and silently does nothing if it is not found.
     */
    static void overlay(Minecraft mc, Component msg) {
        try {
            Object gui = mc.gui;
            Object hud;
            try {
                Field f = gui.getClass().getField("hud");
                hud = f.get(gui);
            } catch (NoSuchFieldException e) {
                hud = gui.getClass().getMethod("hud").invoke(gui);
            }
            Method m = hud.getClass().getMethod("setOverlayMessage", Component.class, boolean.class);
            m.invoke(hud, msg, false);
        } catch (Throwable ignored) {
        }
    }
}
