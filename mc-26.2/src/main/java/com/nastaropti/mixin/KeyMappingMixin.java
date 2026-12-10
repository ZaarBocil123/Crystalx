package com.nastaropti.mixin;

import com.nastaropti.NastaroptiClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
    private void nastaropti$blockDown(CallbackInfoReturnable<Boolean> cir) {
        if (nastaropti$blocked((KeyMapping) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "consumeClick", at = @At("HEAD"), cancellable = true)
    private void nastaropti$blockClick(CallbackInfoReturnable<Boolean> cir) {
        if (nastaropti$blocked((KeyMapping) (Object) this)) cir.setReturnValue(false);
    }

    private static boolean nastaropti$blocked(KeyMapping k) {
        if (!NastaroptiClient.freecam || NastaroptiClient.bypassBlock) return false;
        Options o = Minecraft.getInstance().options;
        return k == o.keyUp || k == o.keyDown || k == o.keyLeft || k == o.keyRight
                || k == o.keyJump || k == o.keyShift || k == o.keySprint
                || k == o.keyAttack || k == o.keyUse;
    }
}
