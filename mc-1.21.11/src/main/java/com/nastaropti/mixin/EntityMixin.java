package com.nastaropti.mixin;

import com.nastaropti.NastaroptiClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void nastaropti$look(double dx, double dy, CallbackInfo ci) {
        if (NastaroptiClient.freecam && (Object) this instanceof LocalPlayer) {
            NastaroptiClient.freecamTurn(dx, dy);
            ci.cancel();
        }
    }

    @Inject(method = "getPickRadius", at = @At("RETURN"), cancellable = true)
    private void nastaropti$hitbox(CallbackInfoReturnable<Float> cir) {
        float extra = NastaroptiClient.hitboxExpand((Entity) (Object) this);
        if (extra > 0f) cir.setReturnValue(cir.getReturnValue() + extra);
    }
}
