package com.nastaropti;

import com.nastaropti.mixin.MinecraftAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWScrollCallback;

import java.util.ArrayList;
import java.util.List;

public class NastaroptiClient implements ClientModInitializer {
    // ---- state ----
    public static boolean freecam = false;
    public static boolean zooming = false;
    public static double zoomFactor = 4.0;
    /** Set while the mod itself reads the player's movement keys, so the freecam key blocker lets it through. */
    public static boolean bypassBlock = false;

    public record Target(int x, int y, int z, int color) {}

    public static volatile List<Target> targets = List.of();
    private static int scanTimer = 0;

    private static Entity camEntity = null;

    private static boolean hubWasDown = false;
    private static boolean freecamWasDown = false;
    private static int mtTimer = 0;
    private static boolean mouseTweaksWasDown = false;
    private static boolean fastCrystalWasDown = false;
    private static boolean fastExpWasDown = false;
    private static boolean chestEspWasDown = false;
    private static boolean scrollHooked = false;

    @Override
    public void onInitializeClient() {
        Config.load();
        EspRenderer.init();
        ClientTickEvents.END_CLIENT_TICK.register(NastaroptiClient::tick);
    }

    // ---- tick ----
    private static void tick(Minecraft c) {
        if (c.player == null || c.level == null) {
            freecam = false;
            zooming = false;
            camEntity = null;
            targets = List.of();
            return;
        }

        long win = GLFW.glfwGetCurrentContext();
        if (win == 0L) return;
        if (!scrollHooked) hookScroll(win);

        // The freecam entity is dropped if something else (respawn, dimension change, ...) took over the camera.
        if (freecam && (camEntity == null || c.getCameraEntity() != camEntity || camEntity.level() != c.level)) {
            freecam = false;
            camEntity = null;
        }

        // Freecam / zoom keys are configured in the Hub (not in Controls), so poll them directly.
        boolean fcDown = c.gui.screen() == null && isDown(win, Config.freecamKey);
        if (fcDown && !freecamWasDown) {
            if (freecam) stopFreecam(c);
            else startFreecam(c);
            msg(c, "Freecam", freecam);
        }
        freecamWasDown = fcDown;

        // Hidden hub key (F9), polled directly so it never shows up in Controls.
        boolean hubDown = GLFW.glfwGetKey(win, Config.HUB_KEY) == GLFW.GLFW_PRESS;
        if (hubDown && !hubWasDown) {
            // Opens only; the Hub is closed with its Done button.
            if (c.gui.screen() == null) Compat.openScreen(c, new HubScreen());
        }
        hubWasDown = hubDown;

        // Optional toggle keys (set in the Hub, next to each option): press once = ON, again = OFF.
        boolean cdDown = c.gui.screen() == null && isDown(win, Config.fastCrystalKey);
        if (cdDown && !fastCrystalWasDown) {
            Config.fastCrystal = !Config.fastCrystal;
            Config.save();
            msg(c, "Fast Crystal", Config.fastCrystal);
        }
        fastCrystalWasDown = cdDown;

        boolean feDown = c.gui.screen() == null && isDown(win, Config.fastExpKey);
        if (feDown && !fastExpWasDown) {
            Config.fastExp = !Config.fastExp;
            Config.save();
            msg(c, "Fast EXP", Config.fastExp);
        }
        fastExpWasDown = feDown;

        boolean ceDown = c.gui.screen() == null && isDown(win, Config.chestEspKey);
        if (ceDown && !chestEspWasDown) {
            Config.chestEsp = !Config.chestEsp;
            Config.save();
            clearTargets();
            msg(c, "Chest ESP", Config.chestEsp);
        }
        chestEspWasDown = ceDown;

        boolean mtDown = c.gui.screen() == null && isDown(win, Config.mouseTweaksKey);
        if (mtDown && !mouseTweaksWasDown && MouseTweaksToggle.available()) {
            Config.mouseTweaks = !Config.mouseTweaks;
            Config.save();
            MouseTweaksToggle.apply();
            msg(c, "Mouse Tweaks", Config.mouseTweaks);
        }
        mouseTweaksWasDown = mtDown;

        zooming = c.gui.screen() == null && isDown(win, Config.zoomKey);

        if (mtTimer++ % 200 == 0) MouseTweaksToggle.apply();

        if (freecam) moveFreecam(c);
        if (Config.chestEsp && --scanTimer <= 0) {
            scanTimer = 10;
            scan(c);
        }
        if (Config.fastCrystal) fastCrystalTick(c);
        if (Config.fastExp) fastExpTick(c);
    }

    private static void msg(Minecraft c, String name, boolean on) {
        Compat.overlay(c, Component.literal("[Nastaropti] " + name + ": " + (on ? "ON" : "OFF")));
    }

    private static boolean isDown(long win, int code) {
        if (code < 0) return false;
        if (code >= Config.MOUSE_BASE) {
            return GLFW.glfwGetMouseButton(win, code - Config.MOUSE_BASE) == GLFW.GLFW_PRESS;
        }
        return GLFW.glfwGetKey(win, code) == GLFW.GLFW_PRESS;
    }

    // ---- zoom (scroll wheel) ----
    // Chains in front of Minecraft's own scroll callback instead of using a mixin, so it does not depend on
    // Minecraft's mouse-handler signature.
    private static void hookScroll(long win) {
        scrollHooked = true;
        final GLFWScrollCallback[] prev = new GLFWScrollCallback[1];
        prev[0] = GLFW.glfwSetScrollCallback(win, (w, xo, yo) -> {
            if (zooming && yo != 0) {
                zoomFactor = Mth.clamp(zoomFactor + Math.signum(yo) * 0.5, 1.5, 30.0);
                return;
            }
            if (prev[0] != null) prev[0].invoke(w, xo, yo);
        });
    }

    // ---- freecam ----
    // The camera is moved by switching Minecraft's camera entity to a detached dummy entity (like spectating
    // a mob). The real player stays where it is.
    private static void startFreecam(Minecraft c) {
        Entity e = EntityTypes.ARMOR_STAND.create(c.level, EntitySpawnReason.COMMAND);
        if (e == null) return;
        Vec3 eye = c.player.getEyePosition();
        float yaw = c.player.getYRot();
        float pitch = c.player.getXRot();
        e.setPos(eye.x, eye.y - e.getEyeHeight(), eye.z);
        e.xo = e.getX();
        e.yo = e.getY();
        e.zo = e.getZ();
        e.setYRot(yaw);
        e.setXRot(pitch);
        e.yRotO = yaw;
        e.xRotO = pitch;
        camEntity = e;
        c.setCameraEntity(e);
        freecam = true;
    }

    private static void stopFreecam(Minecraft c) {
        freecam = false;
        camEntity = null;
        c.setCameraEntity(c.player);
    }

    /** Called from EntityMixin: mouse look while in freecam rotates the dummy instead of the player. */
    public static void freecamTurn(double dx, double dy) {
        Entity e = camEntity;
        if (e == null) return;
        float dYaw = (float) dx * 0.15F;
        float newPitch = Mth.clamp(e.getXRot() + (float) dy * 0.15F, -90.0F, 90.0F);
        float dPitch = newPitch - e.getXRot();
        e.setYRot(e.getYRot() + dYaw);
        e.setXRot(newPitch);
        e.yRotO += dYaw;
        e.xRotO += dPitch;
    }

    private static boolean down(KeyMapping k) {
        bypassBlock = true;
        try {
            return k.isDown();
        } finally {
            bypassBlock = false;
        }
    }

    private static void moveFreecam(Minecraft c) {
        Entity e = camEntity;
        Options o = c.options;
        e.xo = e.getX();
        e.yo = e.getY();
        e.zo = e.getZ();

        double yaw = Math.toRadians(e.getYRot());
        double pitch = Math.toRadians(e.getXRot());
        double fwdX = -Math.sin(yaw) * Math.cos(pitch);
        double fwdY = -Math.sin(pitch);
        double fwdZ = Math.cos(yaw) * Math.cos(pitch);
        double leftX = Math.cos(yaw);
        double leftZ = Math.sin(yaw);

        double dx = 0, dy = 0, dz = 0;
        if (down(o.keyUp))    { dx += fwdX; dy += fwdY; dz += fwdZ; }
        if (down(o.keyDown))  { dx -= fwdX; dy -= fwdY; dz -= fwdZ; }
        if (down(o.keyLeft))  { dx += leftX; dz += leftZ; }
        if (down(o.keyRight)) { dx -= leftX; dz -= leftZ; }
        if (down(o.keyJump))  { dy += 1; }
        if (down(o.keyShift)) { dy -= 1; }

        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len > 0) {
            double speed = down(o.keySprint) ? 1.0 : 0.5;
            e.setPos(e.getX() + dx / len * speed, e.getY() + dy / len * speed, e.getZ() + dz / len * speed);
        }
    }

    // ---- fast crystal ----
    private static void fastCrystalTick(Minecraft c) {
        MinecraftAccessor acc = (MinecraftAccessor) c;
        if (c.player.getMainHandItem().is(Items.END_CRYSTAL)
                && acc.nastaropti$getRightClickDelay() > Config.placeDelay) {
            acc.nastaropti$setRightClickDelay(Config.placeDelay);
        }
        HitResult hit = c.hitResult;
        if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof EndCrystal
                && acc.nastaropti$getMissTime() > Config.hitDelay) {
            acc.nastaropti$setMissTime(Config.hitDelay);
        }
    }

    // ---- fast exp ----
    private static void fastExpTick(Minecraft c) {
        MinecraftAccessor acc = (MinecraftAccessor) c;
        if ((c.player.getMainHandItem().is(Items.EXPERIENCE_BOTTLE)
                || c.player.getOffhandItem().is(Items.EXPERIENCE_BOTTLE))
                && acc.nastaropti$getRightClickDelay() > 0) {
            acc.nastaropti$setRightClickDelay(0);
        }
    }

    public static void clearTargets() {
        targets = List.of();
        scanTimer = 0;
    }

    // ---- chest esp (scan) ----
    private static void scan(Minecraft c) {
        List<Target> out = new ArrayList<>();
        int r = Math.min(c.options.renderDistance().get(), 12);
        int pcx = c.player.blockPosition().getX() >> 4;
        int pcz = c.player.blockPosition().getZ() >> 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                LevelChunk ch = c.level.getChunk(pcx + dx, pcz + dz);
                if (ch == null) continue;
                for (BlockEntity be : new ArrayList<>(ch.getBlockEntities().values())) {
                    int color;
                    if (be instanceof TrappedChestBlockEntity) color = 0xFF3333;
                    else if (be instanceof ChestBlockEntity) color = 0xFFAA00;
                    else if (be instanceof EnderChestBlockEntity) color = 0xAA55FF;
                    else if (be instanceof BarrelBlockEntity) color = 0xC08040;
                    else if (be instanceof ShulkerBoxBlockEntity) color = 0xFF77FF;
                    else continue;
                    out.add(new Target(be.getBlockPos().getX(), be.getBlockPos().getY(), be.getBlockPos().getZ(), color));
                }
            }
        }
        targets = out;
    }
}
