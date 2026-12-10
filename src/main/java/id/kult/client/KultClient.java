package id.kult.client;

import id.kult.client.gui.ChristmasClickGui;
import id.kult.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class KultClient implements ClientModInitializer {
    public static final String NAME = "KultClient";
    public static ModuleManager MODULES;
    public static boolean zooming;

    private static KeyBinding guiKey, zoomKey;

    @Override
    public void onInitializeClient() {
        MODULES = new ModuleManager();
        MODULES.load();

        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kultclient.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.kultclient"));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kultclient.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.kultclient"));

        ClientTickEvents.END_CLIENT_TICK.register(KultClient::tick);
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> MODULES.onRender(ctx));
    }

    private static void tick(MinecraftClient mc) {
        while (guiKey.wasPressed()) {
            if (mc.currentScreen == null) mc.setScreen(new ChristmasClickGui());
        }
        zooming = mc.currentScreen == null && zoomKey.isPressed();
        MODULES.onTick();
    }
}
