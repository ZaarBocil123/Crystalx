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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import java.util.Set;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.BlockHitResult;
import java.util.Map;
import java.util.function.Predicate;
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
            // Opens only; the Hub is closed with Esc.
            if (c.gui.screen() == null) Compat.openScreen(c, new HubScreen());
        }
        hubWasDown = hubDown;

        zooming = c.gui.screen() == null && isDown(win, Config.zoomKey);

        if (mtTimer++ % 200 == 0) MouseTweaksToggle.apply();

        if (freecam) moveFreecam(c);
        if ((Config.chestEsp || Config.blockEsp) && --scanTimer <= 0) {
            scanTimer = Config.blockEsp ? 20 : 10;
            scan(c);
        }
        if (Config.autoAnchor) autoAnchorTick(c, c.gui.screen() == null);
        else if (anchorPrevSlot >= 0) anchorReset(c);
        if (Config.triggerbot) triggerbotTick(c, c.gui.screen() == null);
        if (Config.autoCrystal) autoCrystalTick(c, c.gui.screen() == null);
        if (Config.hopperTotem && c.gui.screen() instanceof InventoryScreen) hopperTotemTick(c, false, true);
        if (Config.fastCrystal) fastCrystalTick(c);
        if (Config.fastExp) fastExpTick(c);
        if (Config.fastObsidian) fastObsidianTick(c);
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

    // ---- fast obsidian (uses the "Place delay" setting) ----
    private static void fastObsidianTick(Minecraft c) {
        MinecraftAccessor acc = (MinecraftAccessor) c;
        if (c.player.getMainHandItem().is(Items.OBSIDIAN)
                && acc.nastaropti$getRightClickDelay() > Config.placeDelay) {
            acc.nastaropti$setRightClickDelay(Config.placeDelay);
        }
    }

    public static void clearTargets() {
        targets = List.of();
        scanTimer = 0;
    }

    // ---- pvp: expand hitbox / triggerbot ----

    /** Called from EntityMixin: extra pick radius (client side raytrace only) for living entities other than you. */
    public static float hitboxExpand(Entity e) {
        if (!Config.hitbox || !(e instanceof LivingEntity)) return 0f;
        Minecraft c = Minecraft.getInstance();
        if (c == null || e == c.player) return 0f;
        return Config.hitboxSize / 10f;
    }

    /** The living entity under the crosshair (not you), or null. */
    private static Entity crosshairLiving(Minecraft c, boolean playersOnly) {
        if (!((c.hitResult) instanceof EntityHitResult ehr)) return null;
        Entity t = ehr.getEntity();
        if (!(t instanceof LivingEntity le) || !le.isAlive() || t == c.player) return null;
        if (playersOnly && !(t instanceof Player)) return null;
        return t;
    }

    private static void attackEntity(Minecraft c, Entity t) {
        c.gameMode.attack(c.player, t);
        c.player.swing(InteractionHand.MAIN_HAND);
    }

    private static void triggerbotTick(Minecraft c, boolean noScreen) {
        if (!noScreen || c.player.isUsingItem()) return;
        int need = weaponCharge(c.player.getMainHandItem());
        if (need <= 0) return;
        Entity t = crosshairLiving(c, Config.triggerPlayersOnly);
        if (t == null) return;
        if (c.player.getAttackStrengthScale(0.5f) < need / 10f) return;
        attackEntity(c, t);
    }

    // ---- weapon filter for the triggerbot ----
    private static final Set<Item> SWORDS = Set.of(Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD,
            Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD);
    private static final Set<Item> AXES = Set.of(Items.WOODEN_AXE, Items.STONE_AXE, Items.IRON_AXE,
            Items.GOLDEN_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE);

    /** Charge (tenths) the held weapon needs before the triggerbot fires, 0 = never with this weapon. */
    private static int weaponCharge(ItemStack stack) {
        Item it = stack.getItem();
        if (SWORDS.contains(it)) return Config.trigSword;
        if (AXES.contains(it)) return Config.trigAxe;
        if (it == Items.MACE) return Config.trigMace;
        if (it == Items.TRIDENT) return Config.trigTrident;
        return Config.trigOther;
    }

    // ---- inventory totem: keeps a totem in your offhand (and optionally in one hotbar slot) ----
    // Only active while your own inventory screen is open (then without any delay).
    private static int hopperTimer = 0;

    private static void totemSwap(Minecraft c, int menuSlot, int button) {
        c.gameMode.handleContainerInput(c.player.inventoryMenu.containerId, menuSlot, button, ContainerInput.SWAP, c.player);
    }

    private static void hopperTotemTick(Minecraft c, boolean noScreen, boolean invOpen) {
        if (!noScreen && !invOpen) return;
        Inventory inv = c.player.getInventory();
        if (!c.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            if (hopperTimer > 0 && !invOpen) {
                hopperTimer--;
                return;
            }
            int found = -1;
            for (int i = 9; i < 36 && found < 0; i++) if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) found = i;
            for (int i = 0; i < 9 && found < 0; i++) if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) found = i;
            if (found >= 0) {
                // menu slots: 9-35 main inventory, 36-44 hotbar; button 40 = offhand
                totemSwap(c, found < 9 ? 36 + found : found, 40);
                hopperTimer = Config.hopperDelay;
                return;
            }
        } else {
            hopperTimer = Config.hopperDelay;
        }
        int hs = Config.totemHotbarSlot;
        if (hs > 0 && !inv.getItem(hs - 1).is(Items.TOTEM_OF_UNDYING)) {
            for (int i = 9; i < 36; i++) {
                if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) {
                    totemSwap(c, i, hs - 1); // button 0-8 = hotbar slot
                    return;
                }
            }
        }
    }

    // ---- auto crystal ----
    // Explosion damage estimate: vanilla crystal formula (power 6) + the armor reduction of whoever is hit.
    // (Without armor the old estimate said "ouch" for every crystal within ~8 blocks, so nothing was ever placed.)
    private static float explosionDamage(double x, double y, double z, Entity e) {
        double dx = x - e.getX(), dy = y - e.getY(), dz = z - e.getZ();
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz) / 12.0;
        if (d > 1.0) return 0f;
        double impact = 1.0 - d;
        float dmg = (float) ((impact * impact + impact) / 2.0 * 7.0 * 12.0 + 1.0);
        if (e instanceof LivingEntity le) {
            float armor = armorOf(le);
            float tough = armor >= 20f ? 6f : (armor >= 10f ? 2f : 0f);
            float pts = Math.min(20f, Math.max(armor / 5f, armor - dmg / (2f + tough / 4f)));
            dmg *= 1f - pts / 25f;
        }
        return dmg;
    }

    /** Armor points of an entity; looked up by reflection so it survives renames between versions. */
    private static float armorOf(LivingEntity le) {
        for (String n : new String[]{"getArmorValue", "getArmor"}) {
            try {
                return ((Number) le.getClass().getMethod(n).invoke(le)).floatValue();
            } catch (Throwable ignored) {
            }
        }
        return 0f;
    }

    private static Player crystalTarget(Minecraft c) {
        Player best = null;
        double bestD = 144.0;
        for (Player p : c.level.players()) {
            if (p == c.player || !p.isAlive() || p.isSpectator()) continue;
            double d = c.player.distanceToSqr(p);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    private static int crystalTimer = 0;

    private static void autoCrystalTick(Minecraft c, boolean noScreen) {
        if (!noScreen) return;
        if (crystalTimer > 0) {
            crystalTimer--;
            return;
        }
        Player target = crystalTarget(c);
        if (target == null) return;
        float myHp = c.player.getHealth() + c.player.getAbsorptionAmount();
        double range = Config.crystalRange;
        Vec3 eye = c.player.getEyePosition();

        // break the best crystal in range
        if (Config.crystalBreak) {
            AABB box = new AABB(eye.x - range, eye.y - range, eye.z - range, eye.x + range, eye.y + range, eye.z + range);
            EndCrystal best = null;
            float bestScore = -1e9f;
            for (EndCrystal cr : c.level.getEntitiesOfClass(EndCrystal.class, box)) {
                if (!cr.isAlive() || c.player.distanceTo(cr) > Math.min(range, 3.5)) continue;
                float self = explosionDamage(cr.getX(), cr.getY(), cr.getZ(), c.player);
                float tgt = explosionDamage(cr.getX(), cr.getY(), cr.getZ(), target);
                if (self > Config.crystalMaxSelf || self >= myHp - 1f || tgt < 4f) continue;
                if (tgt - self > bestScore) {
                    bestScore = tgt - self;
                    best = cr;
                }
            }
            if (best != null) {
                Entity t = best;
                attackEntity(c, t);
                crystalTimer = Config.crystalDelay;
                return;
            }
        }

        // place a crystal on the best obsidian / bedrock block in range
        if (Config.crystalPlace) {
            InteractionHand hand;
            if (c.player.getOffhandItem().is(Items.END_CRYSTAL)) hand = InteractionHand.OFF_HAND;
            else if (c.player.getMainHandItem().is(Items.END_CRYSTAL)) hand = InteractionHand.MAIN_HAND;
            else return;
            BlockPos base = c.player.blockPosition();
            int r = (int) Math.ceil(range);
            BlockPos bestPos = null;
            float bestScore = -1e9f;
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx * dx + dy * dy + dz * dz > range * range) continue;
                        BlockPos bp = new BlockPos(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                        BlockState st = c.level.getBlockState(bp);
                        if (!(st.is(Blocks.OBSIDIAN) || st.is(Blocks.BEDROCK))) continue;
                        BlockPos a1 = bp.above();
                        BlockPos a2 = a1.above();
                        if (!c.level.getBlockState(a1).isAir() || !c.level.getBlockState(a2).isAir()) continue;
                        double cx = a1.getX() + 0.5, cy = a1.getY(), cz = a1.getZ() + 0.5;
                        float self = explosionDamage(cx, cy, cz, c.player);
                        float tgt = explosionDamage(cx, cy, cz, target);
                        if (self > Config.crystalMaxSelf || self >= myHp - 1f || tgt < 4f) continue;
                        if (tgt - self <= bestScore) continue;
                        AABB cb = new AABB(a1.getX(), a1.getY(), a1.getZ(), a1.getX() + 1, a1.getY() + 2, a1.getZ() + 1);
                        if (!c.level.getEntities((Entity) null, cb).isEmpty()) continue;
                        bestScore = tgt - self;
                        bestPos = bp;
                    }
                }
            }
            if (bestPos != null) {
                BlockHitResult hr = new BlockHitResult(new Vec3(bestPos.getX() + 0.5, bestPos.getY() + 1.0, bestPos.getZ() + 0.5),
                        Direction.UP, bestPos, false);
                c.gameMode.useItemOn(c.player, hand, hr);
                c.player.swing(hand);
                crystalTimer = Config.crystalDelay;
            }
        }
    }

    // ---- auto anchor (macro) ----
    // Looking at a respawn anchor: put glowstone in until it has `anchorCharges` charges, then use another item
    // on it to set it off. Every step waits `anchorDelay` ticks.
    private static int anchorTimer = 0;
    private static int anchorPrevSlot = -1;

    private static void anchorReset(Minecraft c) {
        if (anchorPrevSlot >= 0 && Config.anchorSwapBack && c.player != null) {
            c.player.getInventory().setSelectedSlot(anchorPrevSlot);
        }
        anchorPrevSlot = -1;
        anchorTimer = 0;
    }

    private static int findSlot(Inventory inv, boolean glow) {
        int fixed = glow ? Config.anchorGlowSlot : Config.anchorBoomSlot;
        if (fixed > 0) return fixed - 1;
        if (glow) {
            for (int i = 0; i < 9; i++) if (inv.getItem(i).is(Items.GLOWSTONE)) return i;
            return -1;
        }
        for (int i = 0; i < 9; i++) if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) return i;
        int cur = inv.getSelectedSlot();
        if (!inv.getItem(cur).is(Items.GLOWSTONE)) return cur;
        for (int i = 0; i < 9; i++) if (!inv.getItem(i).is(Items.GLOWSTONE)) return i;
        return -1;
    }

    private static void autoAnchorTick(Minecraft c, boolean noScreen) {
        HitResult hit = c.hitResult;
        if (!noScreen || !(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK) {
            if (anchorPrevSlot >= 0) anchorReset(c);
            return;
        }
        BlockState st = c.level.getBlockState(bhr.getBlockPos());
        if (!st.is(Blocks.RESPAWN_ANCHOR)) {
            if (anchorPrevSlot >= 0) anchorReset(c);
            return;
        }
        if (anchorTimer > 0) {
            anchorTimer--;
            return;
        }
        Inventory inv = c.player.getInventory();
        boolean charge = st.getValue(RespawnAnchorBlock.CHARGE) < Config.anchorCharges;
        int slot = findSlot(inv, charge);
        if (slot < 0 || slot > 8) return;
        if (anchorPrevSlot < 0) anchorPrevSlot = inv.getSelectedSlot();
        inv.setSelectedSlot(slot);
        c.gameMode.useItemOn(c.player, InteractionHand.MAIN_HAND, bhr);
        c.player.swing(InteractionHand.MAIN_HAND);
        anchorTimer = Config.anchorDelay;
    }

    // ---- esp scan (chests + picked blocks) ----
    private static final int MAX_BLOCK_TARGETS = 1500;

    private static void scan(Minecraft c) {
        List<Target> out = new ArrayList<>();
        int r = Math.min(c.options.renderDistance().get(), Config.blockEsp ? 8 : 12);
        int pcx = c.player.blockPosition().getX() >> 4;
        int pcz = c.player.blockPosition().getZ() >> 4;
        Map<Block, Integer> wanted = Config.blockEsp ? BlockEsp.active() : Map.of();
        Predicate<BlockState> pred = s -> wanted.containsKey(s.getBlock());
        int blockCount = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                LevelChunk ch = c.level.getChunk(pcx + dx, pcz + dz);
                if (ch == null || ch instanceof EmptyLevelChunk) continue;
                if (Config.chestEsp) {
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
                if (!wanted.isEmpty() && blockCount < MAX_BLOCK_TARGETS) {
                    LevelChunkSection[] secs = ch.getSections();
                    int minSec = ch.getMinSectionY();
                    for (int i = 0; i < secs.length && blockCount < MAX_BLOCK_TARGETS; i++) {
                        LevelChunkSection sec = secs[i];
                        if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(pred)) continue;
                        int baseX = (pcx + dx) << 4;
                        int baseY = (minSec + i) << 4;
                        int baseZ = (pcz + dz) << 4;
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                for (int x = 0; x < 16; x++) {
                                    Integer col = wanted.get(sec.getBlockState(x, y, z).getBlock());
                                    if (col == null) continue;
                                    out.add(new Target(baseX + x, baseY + y, baseZ + z, col));
                                    if (++blockCount >= MAX_BLOCK_TARGETS) y = z = x = 16;
                                }
                            }
                        }
                    }
                }
            }
        }
        targets = out;
    }
}
