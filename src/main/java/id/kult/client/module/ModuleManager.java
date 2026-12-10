package id.kult.client.module;

import id.kult.client.module.modules.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class ModuleManager {
    private final List<Module> modules = new ArrayList<>();
    private final Set<Module> held = new HashSet<>();
    private final Path configFile = FabricLoader.getInstance().getConfigDir().resolve("kultclient.properties");

    public ModuleManager() {
        // Movement
        modules.add(new ToggleSprint());
        // Render
        modules.add(new FullBright());
        // HUD
        modules.add(new Watermark());
        modules.add(new ModuleList());
        modules.add(new InfoHud());
        modules.add(new Keystrokes());
        // Christmas
        modules.add(new Snowfall());
        modules.add(new ChristmasCountdown());
    }

    public List<Module> getModules() { return modules; }

    public List<Module> byCategory(Category category) {
        return modules.stream().filter(m -> m.getCategory() == category).toList();
    }

    public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        long window = mc.getWindow().getHandle();
        for (Module m : modules) {
            if (m.getKey() != GLFW.GLFW_KEY_UNKNOWN) {
                boolean down = mc.currentScreen == null && InputUtil.isKeyPressed(window, m.getKey());
                if (down && !held.contains(m)) m.toggle();
                if (down) held.add(m); else held.remove(m);
            }
            if (m.isEnabled() && mc.player != null) m.onTick();
        }
    }

    public void onRender(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || mc.player == null) return;
        for (Module m : modules) if (m.isEnabled()) m.onRender(ctx);
    }

    public void load() {
        if (!Files.exists(configFile)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(configFile)) {
            p.load(r);
        } catch (IOException e) {
            return;
        }
        for (Module m : modules) {
            String on = p.getProperty(m.getName() + ".enabled");
            if (on != null) m.setEnabled(Boolean.parseBoolean(on));
            String key = p.getProperty(m.getName() + ".key");
            if (key != null) {
                try { m.setKey(Integer.parseInt(key)); } catch (NumberFormatException ignored) {}
            }
        }
    }

    public void save() {
        Properties p = new Properties();
        for (Module m : modules) {
            p.setProperty(m.getName() + ".enabled", String.valueOf(m.isEnabled()));
            p.setProperty(m.getName() + ".key", String.valueOf(m.getKey()));
        }
        try (Writer w = Files.newBufferedWriter(configFile)) {
            p.store(w, "KultClient config");
        } catch (IOException ignored) {}
    }
}
