package com.nastaropti.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
    @Accessor("itemUseCooldown")
    int nastaropti$getItemUseCooldown();

    @Accessor("itemUseCooldown")
    void nastaropti$setItemUseCooldown(int value);

    @Accessor("attackCooldown")
    int nastaropti$getAttackCooldown();

    @Accessor("attackCooldown")
    void nastaropti$setAttackCooldown(int value);
}
