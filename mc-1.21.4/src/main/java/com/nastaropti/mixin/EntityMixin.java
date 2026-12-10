package com.nastaropti.mixin;

import com.nastaropti.NastaroptiClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void nastaropti$look(double dx, double dy, CallbackInfo ci) {
        if (NastaroptiClient.freecam && (Object) this instanceof ClientPlayerEntity) {
            NastaroptiClient.fyaw += (float) dx * 0.15F;
            NastaroptiClient.fpitch = MathHelper.clamp(NastaroptiClient.fpitch + (float) dy * 0.15F, -90.0F, 90.0F);
            ci.cancel();
        }
    }
}
