package com.nastaropti.mixin;

import com.nastaropti.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
    // Runs after the attack packet has been sent, so the server still gets the hit.
    @Inject(method = "attackEntity", at = @At("TAIL"))
    private void nastaropti$afterAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (!(target instanceof EndCrystalEntity)) return;
        if (player != MinecraftClient.getInstance().player) return;

        // Crystal Optimizer: remove the crystal client-side right away instead of
        // waiting for the server's destroy packet, so the spot is free to re-place on.
        if (Config.crystalOptimizer) {
            target.setRemoved(Entity.RemovalReason.KILLED);
            target.onRemoved();
        }

        // Dtap Optimizer: clear both cooldowns right after breaking a crystal so the
        // next place/hit (the second "tap") can go out on the very next input.
        if (Config.dtapOptimizer) {
            MinecraftClientAccessor acc = (MinecraftClientAccessor) MinecraftClient.getInstance();
            acc.nastaropti$setItemUseCooldown(0);
            acc.nastaropti$setAttackCooldown(0);
        }
    }
}
