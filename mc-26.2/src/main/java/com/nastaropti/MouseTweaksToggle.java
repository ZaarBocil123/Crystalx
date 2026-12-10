package com.nastaropti;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Turns the bundled Mouse Tweaks on/off at runtime by flipping its own tweak flags (RMB / LMB / wheel tweak).
 * Done by reflection so there is no compile-time dependency on Mouse Tweaks internals. The Config object is
 * searched in several places (getInstance(), static fields of Config, static fields of Main); if nothing usable
 * is found {@link #available()} is false and the Hub shows N/A. Mouse Tweaks' own config file is never written.
 */
public final class MouseTweaksToggle {
    private static boolean resolved = false;
    private static boolean available = false;
    private static Object instance = null;
    private static final List<Field> FIELDS = new ArrayList<>();
    private static boolean[] original = new boolean[0];
    private static Boolean lastApplied = null;
    private static String status = "not resolved";

    private MouseTweaksToggle() {}

    private static Class<?> load(String name) {
        try {
            return Class.forName(name, true, MouseTweaksToggle.class.getClassLoader());
        } catch (Throwable t) {
            return null;
        }
    }

    private static void collectInstances(Class<?> holder, Class<?> cfg, Set<Object> out) {
        if (holder == null) return;
        try {
            for (Method m : holder.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 0
                        && cfg.isAssignableFrom(m.getReturnType())) {
                    m.setAccessible(true);
                    Object o = m.invoke(null);
                    if (o != null) out.add(o);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            for (Field f : holder.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) && cfg.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object o = f.get(null);
                    if (o != null) out.add(o);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> cfg = load("yalter.mousetweaks.Config");
            if (cfg == null) {
                status = "yalter.mousetweaks.Config not found";
                return;
            }
            Set<Object> candidates = new LinkedHashSet<>();
            collectInstances(cfg, cfg, candidates);
            collectInstances(load("yalter.mousetweaks.Main"), cfg, candidates);
            collectInstances(load("yalter.mousetweaks.MouseTweaks"), cfg, candidates);

            List<Field> tweakFields = new ArrayList<>();
            for (Field f : cfg.getDeclaredFields()) {
                if (f.getType() != boolean.class || Modifier.isFinal(f.getModifiers())) continue;
                if (!f.getName().toLowerCase(Locale.ROOT).contains("tweak")) continue;
                f.setAccessible(true);
                tweakFields.add(f);
            }
            Object inst = candidates.isEmpty() ? null : candidates.iterator().next();
            for (Field f : tweakFields) {
                if (Modifier.isStatic(f.getModifiers()) || inst != null) FIELDS.add(f);
            }
            instance = inst;
            original = new boolean[FIELDS.size()];
            for (int i = 0; i < FIELDS.size(); i++) {
                Field f = FIELDS.get(i);
                original[i] = f.getBoolean(Modifier.isStatic(f.getModifiers()) ? null : instance);
            }
            available = !FIELDS.isEmpty();
            status = available ? "ok (" + FIELDS.size() + " flags)" : "no tweak flags / config instance found";
        } catch (Throwable t) {
            available = false;
            status = "error: " + t;
        }
        System.out.println("[Nastaropti] Mouse Tweaks toggle: " + status);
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
