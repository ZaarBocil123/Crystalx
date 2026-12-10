package com.nastaropti;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns the bundled Mouse Tweaks on/off at runtime by flipping its own tweak flags (RMB / LMB / wheel tweak).
 * Done by reflection so there is no compile-time dependency on Mouse Tweaks internals: if the class or fields
 * are not found, {@link #available()} is false and the Hub shows "N/A". Mouse Tweaks' config file is never written.
 */
public final class MouseTweaksToggle {
    private static boolean resolved = false;
    private static boolean available = false;
    private static Object instance = null;
    private static final List<Field> FIELDS = new ArrayList<>();
    private static boolean[] original = new boolean[0];
    private static Boolean lastApplied = null;

    private MouseTweaksToggle() {}

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> c = Class.forName("yalter.mousetweaks.Config", true, MouseTweaksToggle.class.getClassLoader());
            Object inst = null;
            try {
                Method m = c.getMethod("getInstance");
                inst = m.invoke(null);
            } catch (NoSuchMethodException ignored) {
            }
            for (Field f : c.getDeclaredFields()) {
                if (f.getType() != boolean.class) continue;
                if (!f.getName().toLowerCase(Locale.ROOT).contains("tweak")) continue;
                if (Modifier.isFinal(f.getModifiers())) continue;
                if (!Modifier.isStatic(f.getModifiers()) && inst == null) continue;
                f.setAccessible(true);
                FIELDS.add(f);
            }
            instance = inst;
            original = new boolean[FIELDS.size()];
            for (int i = 0; i < FIELDS.size(); i++) {
                Field f = FIELDS.get(i);
                original[i] = f.getBoolean(Modifier.isStatic(f.getModifiers()) ? null : instance);
            }
            available = !FIELDS.isEmpty();
        } catch (Throwable t) {
            available = false;
        }
    }

    public static boolean available() {
        resolve();
        return available;
    }

    /** Applies Config.mouseTweaks. ON restores Mouse Tweaks' own settings, OFF disables all of its tweaks. */
    public static void apply() {
        resolve();
        if (!available) return;
        boolean on = Config.mouseTweaks;
        if (on && Boolean.TRUE.equals(lastApplied)) return; // nothing to re-enforce while enabled
        try {
            for (int i = 0; i < FIELDS.size(); i++) {
                Field f = FIELDS.get(i);
                f.setBoolean(Modifier.isStatic(f.getModifiers()) ? null : instance, on ? original[i] : false);
            }
            lastApplied = on;
        } catch (Throwable ignored) {
        }
    }
}
