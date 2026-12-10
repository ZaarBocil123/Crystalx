package com.nastaropti;

import com.mojang.blaze3d.systems.RenderSystem;
import com.nastaropti.mixin.KeyBindingAccessor;
import com.nastaropti.mixin.MinecraftClientAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.entity.TrappedChestBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import java.util.Set;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.EmptyChunk;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class NastaroptiClient implements ClientModInitializer {
    // ---- state ----
    public static boolean freecam = false;
    public static boolean zooming = false;
    public static double zoomFactor = 4.0;

    public static double fx, fy, fz, pfx, pfy, pfz;
    public static float fyaw, fpitch;

    private record Target(BlockPos pos, int color) {}
    private static final List<Target> targets = new ArrayList<>();
    private static int scanTimer = 0;

    private static boolean hubWasDown = false;    // hidden hub key (F9), not in Controls
    private static boolean freecamWasDown = false;
    private static int mtTimer = 0;

    @Override
    public void onInitializeClient() {
        Config.load();
        ClientTickEvents.END_CLIENT_TICK.register(NastaroptiClient::tick);
        WorldRenderEvents.LAST.register(ctx -> renderEsp(ctx.matrixStack(), ctx.camera().getPos()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            freecam = false;
            zooming = false;
            targets.clear();
        });
    }

    // ---- tick ----
    private static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null) {
            freecam = false;
            zooming = false;
            return;
        }

        // Freecam / zoom keys are configured in the Hub (not in Controls), so poll them directly.
        boolean fcDown = c.currentScreen == null && isDown(c, Config.freecamKey);
        if (fcDown && !freecamWasDown) {
            freecam = !freecam;
            if (freecam) {
                Vec3d p = c.gameRenderer.getCamera().getPos();
                fx = pfx = p.x;
                fy = pfy = p.y;
                fz = pfz = p.z;
                fyaw = c.player.getYaw();
                fpitch = c.player.getPitch();
            }
            msg(c, "Freecam", freecam);
        }
        freecamWasDown = fcDown;

        // Hidden hub key: F9, polled directly so it never shows up in Controls.
        boolean hubDown = InputUtil.isKeyPressed(c.getWindow().getHandle(), GLFW.GLFW_KEY_F9);
        if (hubDown && !hubWasDown) {
            // Opens only; the Hub is closed with Esc.
            if (c.currentScreen == null) c.setScreen(new HubScreen());
        }
        hubWasDown = hubDown;

        zooming = c.currentScreen == null && isDown(c, Config.zoomKey);

        if (mtTimer++ % 200 == 0) MouseTweaksToggle.apply();

        if (freecam) moveFreecam(c);
        if ((Config.chestEsp || Config.blockEsp) && --scanTimer <= 0) {
            scanTimer = Config.blockEsp ? 20 : 10;
            scan(c);
        }
        if (Config.autoAnchor) autoAnchorTick(c, c.currentScreen == null);
        else if (anchorPrevSlot >= 0) anchorReset(c);
        if (Config.triggerbot) triggerbotTick(c, c.currentScreen == null);
        if (Config.autoCrystal) autoCrystalTick(c, c.currentScreen == null);
        if (Config.hopperTotem && c.currentScreen instanceof InventoryScreen) hopperTotemTick(c, false, true);
        if (Config.fastCrystal) fastCrystalTick(c);
        if (Config.fastExp) fastExpTick(c);
        if (Config.fastObsidian) fastObsidianTick(c);
    }

    private static void msg(MinecraftClient c, String name, boolean on) {
        c.player.sendMessage(Text.literal("[Nastaropti] " + name + ": " + (on ? "ON" : "OFF")), true);
    }

    // ---- freecam ----
    private static boolean isDown(MinecraftClient c, int code) {
        if (code < 0) return false;
        long window = c.getWindow().getHandle();
        if (code >= Config.MOUSE_BASE) {
            return GLFW.glfwGetMouseButton(window, code - Config.MOUSE_BASE) == GLFW.GLFW_PRESS;
        }
        return InputUtil.isKeyPressed(window, code);
    }

    private static boolean down(MinecraftClient c, KeyBinding k) {
        InputUtil.Key key = ((KeyBindingAccessor) k).nastaropti$getBoundKey();
        long window = c.getWindow().getHandle();
        if (key.getCategory() == InputUtil.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getCode()) == GLFW.GLFW_PRESS;
        }
        if (key.getCategory() == InputUtil.Type.KEYSYM) {
            return InputUtil.isKeyPressed(window, key.getCode());
        }
        return false;
    }

    private static void moveFreecam(MinecraftClient c) {
        GameOptions o = c.options;
        pfx = fx;
        pfy = fy;
        pfz = fz;

        double yaw = Math.toRadians(fyaw);
        double pitch = Math.toRadians(fpitch);
        double fwdX = -Math.sin(yaw) * Math.cos(pitch);
        double fwdY = -Math.sin(pitch);
        double fwdZ = Math.cos(yaw) * Math.cos(pitch);
        double leftX = Math.cos(yaw);
        double leftZ = Math.sin(yaw);

        double dx = 0, dy = 0, dz = 0;
        if (down(c, o.forwardKey)) { dx += fwdX; dy += fwdY; dz += fwdZ; }
        if (down(c, o.backKey))    { dx -= fwdX; dy -= fwdY; dz -= fwdZ; }
        if (down(c, o.leftKey))    { dx += leftX; dz += leftZ; }
        if (down(c, o.rightKey))   { dx -= leftX; dz -= leftZ; }
        if (down(c, o.jumpKey))    { dy += 1; }
        if (down(c, o.sneakKey))   { dy -= 1; }

        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len > 0) {
            double speed = down(c, o.sprintKey) ? 1.0 : 0.5;
            fx += dx / len * speed;
            fy += dy / len * speed;
            fz += dz / len * speed;
        }
    }

    // ---- fast crystal ----
    private static void fastCrystalTick(MinecraftClient c) {
        MinecraftClientAccessor acc = (MinecraftClientAccessor) c;
        if (c.player.getMainHandStack().isOf(Items.END_CRYSTAL)
                && acc.nastaropti$getItemUseCooldown() > Config.placeDelay) {
            acc.nastaropti$setItemUseCooldown(Config.placeDelay);
        }
        HitResult hit = c.crosshairTarget;
        if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof EndCrystalEntity
                && acc.nastaropti$getAttackCooldown() > Config.hitDelay) {
            acc.nastaropti$setAttackCooldown(Config.hitDelay);
        }
    }

    // ---- fast exp ----
    private static void fastExpTick(MinecraftClient c) {
        MinecraftClientAccessor acc = (MinecraftClientAccessor) c;
        if ((c.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE)
                || c.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE))
                && acc.nastaropti$getItemUseCooldown() > 0) {
            acc.nastaropti$setItemUseCooldown(0);
        }
    }

    // ---- fast obsidian (uses the "Place delay" setting) ----
    private static void fastObsidianTick(MinecraftClient c) {
        MinecraftClientAccessor acc = (MinecraftClientAccessor) c;
        if (c.player.getMainHandStack().isOf(Items.OBSIDIAN)
                && acc.nastaropti$getItemUseCooldown() > Config.placeDelay) {
            acc.nastaropti$setItemUseCooldown(Config.placeDelay);
        }
    }

    public static void clearTargets() {
        targets.clear();
        scanTimer = 0;
    }

    // ---- pvp: expand hitbox / triggerbot ----

    /** Called from EntityMixin: extra pick radius (client side raytrace only) for living entities other than you. */
    public static float hitboxExpand(Entity e) {
        if (!Config.hitbox || !(e instanceof LivingEntity)) return 0f;
        MinecraftClient c = MinecraftClient.getInstance();
        if (c == null || e == c.player) return 0f;
        return Config.hitboxSize / 10f;
    }

    /** The living entity under the crosshair (not you), or null. */
    private static Entity crosshairLiving(MinecraftClient c, boolean playersOnly) {
        if (!((c.crosshairTarget) instanceof EntityHitResult ehr)) return null;
        Entity t = ehr.getEntity();
        if (!(t instanceof LivingEntity le) || !le.isAlive() || t == c.player) return null;
        if (playersOnly && !(t instanceof PlayerEntity)) return null;
        return t;
    }

    private static void attackEntity(MinecraftClient c, Entity t) {
        c.interactionManager.attackEntity(c.player, t);
        c.player.swingHand(Hand.MAIN_HAND);
    }

    private static void triggerbotTick(MinecraftClient c, boolean noScreen) {
        if (!noScreen || c.player.isUsingItem()) return;
        int need = weaponCharge(c.player.getMainHandStack());
        if (need <= 0) return;
        Entity t = crosshairLiving(c, Config.triggerPlayersOnly);
        if (t == null) return;
        if (c.player.getAttackCooldownProgress(0.5f) < need / 10f) return;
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

    private static void totemSwap(MinecraftClient c, int menuSlot, int button) {
        c.interactionManager.clickSlot(c.player.playerScreenHandler.syncId, menuSlot, button, SlotActionType.SWAP, c.player);
    }

    private static void hopperTotemTick(MinecraftClient c, boolean noScreen, boolean invOpen) {
        if (!noScreen && !invOpen) return;
        PlayerInventory inv = c.player.getInventory();
        if (!c.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
            if (hopperTimer > 0 && !invOpen) {
                hopperTimer--;
                return;
            }
            int found = -1;
            for (int i = 9; i < 36 && found < 0; i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) found = i;
            for (int i = 0; i < 9 && found < 0; i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) found = i;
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
        if (hs > 0 && !inv.getStack(hs - 1).isOf(Items.TOTEM_OF_UNDYING)) {
            for (int i = 9; i < 36; i++) {
                if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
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
            float armor = le.getArmor();
            float tough = armor >= 20f ? 6f : (armor >= 10f ? 2f : 0f);
            float pts = Math.min(20f, Math.max(armor / 5f, armor - dmg / (2f + tough / 4f)));
            dmg *= 1f - pts / 25f;
        }
        return dmg;
    }

    private static PlayerEntity crystalTarget(MinecraftClient c) {
        PlayerEntity best = null;
        double bestD = 144.0;
        for (PlayerEntity p : c.world.getPlayers()) {
            if (p == c.player || !p.isAlive() || p.isSpectator()) continue;
            double d = c.player.squaredDistanceTo(p);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    private static int crystalTimer = 0;

    private static void autoCrystalTick(MinecraftClient c, boolean noScreen) {
        if (!noScreen) return;
        if (crystalTimer > 0) {
            crystalTimer--;
            return;
        }
        PlayerEntity target = crystalTarget(c);
        if (target == null) return;
        float myHp = c.player.getHealth() + c.player.getAbsorptionAmount();
        double range = Config.crystalRange;
        Vec3d eye = c.player.getEyePos();

        // break the best crystal in range
        if (Config.crystalBreak) {
            Box box = new Box(eye.x - range, eye.y - range, eye.z - range, eye.x + range, eye.y + range, eye.z + range);
            EndCrystalEntity best = null;
            float bestScore = -1e9f;
            for (EndCrystalEntity cr : c.world.getEntitiesByClass(EndCrystalEntity.class, box, e -> true)) {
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
            Hand hand;
            if (c.player.getOffHandStack().isOf(Items.END_CRYSTAL)) hand = Hand.OFF_HAND;
            else if (c.player.getMainHandStack().isOf(Items.END_CRYSTAL)) hand = Hand.MAIN_HAND;
            else return;
            BlockPos base = c.player.getBlockPos();
            int r = (int) Math.ceil(range);
            BlockPos bestPos = null;
            float bestScore = -1e9f;
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx * dx + dy * dy + dz * dz > range * range) continue;
                        BlockPos bp = new BlockPos(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                        BlockState st = c.world.getBlockState(bp);
                        if (!(st.isOf(Blocks.OBSIDIAN) || st.isOf(Blocks.BEDROCK))) continue;
                        BlockPos a1 = bp.up();
                        BlockPos a2 = a1.up();
                        if (!c.world.getBlockState(a1).isAir() || !c.world.getBlockState(a2).isAir()) continue;
                        double cx = a1.getX() + 0.5, cy = a1.getY(), cz = a1.getZ() + 0.5;
                        float self = explosionDamage(cx, cy, cz, c.player);
                        float tgt = explosionDamage(cx, cy, cz, target);
                        if (self > Config.crystalMaxSelf || self >= myHp - 1f || tgt < 4f) continue;
                        if (tgt - self <= bestScore) continue;
                        Box cb = new Box(a1.getX(), a1.getY(), a1.getZ(), a1.getX() + 1, a1.getY() + 2, a1.getZ() + 1);
                        if (!c.world.getOtherEntities((Entity) null, cb).isEmpty()) continue;
                        bestScore = tgt - self;
                        bestPos = bp;
                    }
                }
            }
            if (bestPos != null) {
                BlockHitResult hr = new BlockHitResult(new Vec3d(bestPos.getX() + 0.5, bestPos.getY() + 1.0, bestPos.getZ() + 0.5),
                        Direction.UP, bestPos, false);
                c.interactionManager.interactBlock(c.player, hand, hr);
                c.player.swingHand(hand);
                crystalTimer = Config.crystalDelay;
            }
        }
    }

    // ---- auto anchor (macro) ----
    // Looking at a respawn anchor: put glowstone in until it has `anchorCharges` charges, then use another item
    // on it to set it off. Every step waits `anchorDelay` ticks.
    private static int anchorTimer = 0;
    private static int anchorPrevSlot = -1;

    private static void anchorReset(MinecraftClient c) {
        if (anchorPrevSlot >= 0 && Config.anchorSwapBack && c.player != null) {
            c.player.getInventory().selectedSlot = anchorPrevSlot;
        }
        anchorPrevSlot = -1;
        anchorTimer = 0;
    }

    private static int findSlot(PlayerInventory inv, boolean glow) {
        int fixed = glow ? Config.anchorGlowSlot : Config.anchorBoomSlot;
        if (fixed > 0) return fixed - 1;
        if (glow) {
            for (int i = 0; i < 9; i++) if (inv.getStack(i).isOf(Items.GLOWSTONE)) return i;
            return -1;
        }
        for (int i = 0; i < 9; i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return i;
        int cur = inv.selectedSlot;
        if (!inv.getStack(cur).isOf(Items.GLOWSTONE)) return cur;
        for (int i = 0; i < 9; i++) if (!inv.getStack(i).isOf(Items.GLOWSTONE)) return i;
        return -1;
    }

    private static void autoAnchorTick(MinecraftClient c, boolean noScreen) {
        HitResult hit = c.crosshairTarget;
        if (!noScreen || !(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK) {
            if (anchorPrevSlot >= 0) anchorReset(c);
            return;
        }
        BlockState st = c.world.getBlockState(bhr.getBlockPos());
        if (!st.isOf(Blocks.RESPAWN_ANCHOR)) {
            if (anchorPrevSlot >= 0) anchorReset(c);
            return;
        }
        if (anchorTimer > 0) {
            anchorTimer--;
            return;
        }
        PlayerInventory inv = c.player.getInventory();
        boolean charge = st.get(RespawnAnchorBlock.CHARGES) < Config.anchorCharges;
        int slot = findSlot(inv, charge);
        if (slot < 0 || slot > 8) return;
        if (anchorPrevSlot < 0) anchorPrevSlot = inv.selectedSlot;
        inv.selectedSlot = slot;
        c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, bhr);
        c.player.swingHand(Hand.MAIN_HAND);
        anchorTimer = Config.anchorDelay;
    }

    // ---- esp scan (chests + picked blocks) ----
    private static final int MAX_BLOCK_TARGETS = 1500;

    private static void scan(MinecraftClient c) {
        targets.clear();
        int r = Math.min(c.options.getViewDistance().getValue(), Config.blockEsp ? 8 : 12);
        ChunkPos pc = c.player.getChunkPos();
        Map<Block, Integer> wanted = Config.blockEsp ? BlockEsp.active() : Map.of();
        Predicate<BlockState> pred = s -> wanted.containsKey(s.getBlock());
        int blockCount = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                WorldChunk ch = c.world.getChunkManager().getWorldChunk(pc.x + dx, pc.z + dz);
                if (ch == null || ch instanceof EmptyChunk) continue;
                if (Config.chestEsp) {
                    for (BlockEntity be : new ArrayList<>(ch.getBlockEntities().values())) {
                        int color;
                        if (be instanceof TrappedChestBlockEntity) color = 0xFF3333;
                        else if (be instanceof ChestBlockEntity) color = 0xFFAA00;
                        else if (be instanceof EnderChestBlockEntity) color = 0xAA55FF;
                        else if (be instanceof BarrelBlockEntity) color = 0xC08040;
                        else if (be instanceof ShulkerBoxBlockEntity) color = 0xFF77FF;
                        else continue;
                        targets.add(new Target(be.getPos(), color));
                    }
                }
                if (!wanted.isEmpty() && blockCount < MAX_BLOCK_TARGETS) {
                    ChunkSection[] secs = ch.getSectionArray();
                    int minSec = ch.getBottomSectionCoord();
                    for (int i = 0; i < secs.length && blockCount < MAX_BLOCK_TARGETS; i++) {
                        ChunkSection sec = secs[i];
                        if (sec == null || sec.isEmpty() || !sec.hasAny(pred)) continue;
                        int baseX = (pc.x + dx) << 4;
                        int baseY = (minSec + i) << 4;
                        int baseZ = (pc.z + dz) << 4;
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                for (int x = 0; x < 16; x++) {
                                    Integer col = wanted.get(sec.getBlockState(x, y, z).getBlock());
                                    if (col == null) continue;
                                    targets.add(new Target(new BlockPos(baseX + x, baseY + y, baseZ + z), col));
                                    if (++blockCount >= MAX_BLOCK_TARGETS) y = z = x = 16;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void renderEsp(MatrixStack ms, Vec3d cam) {
        if (!(Config.chestEsp || Config.blockEsp) || targets.isEmpty() || ms == null) return;
        Matrix4f mat = ms.peek().getPositionMatrix();

        BufferBuilder buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        for (Target t : targets) {
            float x1 = (float) (t.pos().getX() - cam.x);
            float y1 = (float) (t.pos().getY() - cam.y);
            float z1 = (float) (t.pos().getZ() - cam.z);
            box(buf, mat, x1, y1, z1, x1 + 1, y1 + 1, z1 + 1, t.color());
        }

        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.lineWidth(2.0f);
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void line(BufferBuilder b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int bl) {
        b.vertex(m, x1, y1, z1).color(r, g, bl, 255);
        b.vertex(m, x2, y2, z2).color(r, g, bl, 255);
    }

    private static void box(BufferBuilder b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, bl = rgb & 255;
        // bottom
        line(b, m, x1, y1, z1, x2, y1, z1, r, g, bl);
        line(b, m, x2, y1, z1, x2, y1, z2, r, g, bl);
        line(b, m, x2, y1, z2, x1, y1, z2, r, g, bl);
        line(b, m, x1, y1, z2, x1, y1, z1, r, g, bl);
        // top
        line(b, m, x1, y2, z1, x2, y2, z1, r, g, bl);
        line(b, m, x2, y2, z1, x2, y2, z2, r, g, bl);
        line(b, m, x2, y2, z2, x1, y2, z2, r, g, bl);
        line(b, m, x1, y2, z2, x1, y2, z1, r, g, bl);
        // pillars
        line(b, m, x1, y1, z1, x1, y2, z1, r, g, bl);
        line(b, m, x2, y1, z1, x2, y2, z1, r, g, bl);
        line(b, m, x2, y1, z2, x2, y2, z2, r, g, bl);
        line(b, m, x1, y1, z2, x1, y2, z2, r, g, bl);
    }
}
