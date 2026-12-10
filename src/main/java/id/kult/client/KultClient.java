package id.kult.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class KultClient implements ClientModInitializer {
    public static final List<Module> MODULES = new ArrayList<>();
    public static Module HUD, FULLBRIGHT, SPRINT, ZOOM, SNOW;
    public static boolean zooming;
    private static KeyBinding guiKey, zoomKey;

    @Override
    public void onInitializeClient() {
        HUD = add(new Module("HUD", "Watermark, FPS & koordinat", true));
        FULLBRIGHT = add(new Module("Fullbright", "Terang di tempat gelap", false));
        SPRINT = add(new Module("ToggleSprint", "Lari otomatis saat maju", false));
        ZOOM = add(new Module("Zoom", "Tahan C untuk zoom", true));
        SNOW = add(new Module("Snow", "Efek salju di ClickGUI", true));

        FULLBRIGHT.onDisable = () -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player != null) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        };

        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kultclient.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.kultclient"));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kultclient.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.kultclient"));

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudRenderCallback.EVENT.register(Hud::render);
    }

    private static Module add(Module m) { MODULES.add(m); return m; }

    private void tick(MinecraftClient mc) {
        while (guiKey.wasPressed()) mc.setScreen(new ClickGuiScreen());
        zooming = ZOOM.enabled && zoomKey.isPressed();
        if (mc.player == null) return;

        if (SPRINT.enabled && mc.player.forwardSpeed > 0 && !mc.player.isSneaking()
                && !mc.player.horizontalCollision) {
            mc.player.setSprinting(true);
        }
        if (FULLBRIGHT.enabled && !mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
            mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, -1, 0, false, false, false));
        }
    }
}
