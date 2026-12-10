package com.nastaropti.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("rightClickDelay")
    int nastaropti$getRightClickDelay();

    @Accessor("rightClickDelay")
    void nastaropti$setRightClickDelay(int value);

    @Accessor("missTime")
    int nastaropti$getMissTime();

    @Accessor("missTime")
    void nastaropti$setMissTime(int value);
}
