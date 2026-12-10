package com.nastaropti.mixin;

import com.nastaropti.NastaroptiClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zoom: while the zoom key is held, the FOV option reads back as (FOV / zoomFactor). This avoids depending on
 * GameRenderer's FOV method, whose signature changes between versions.
 */
@Mixin(OptionInstance.class)
public abstract class OptionInstanceMixin<T> {
    @SuppressWarnings("unchecked")
    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void nastaropti$zoom(CallbackInfoReturnable<T> cir) {
        if (!NastaroptiClient.zooming) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) return;
        if ((Object) this != mc.options.fov()) return;
        Object v = cir.getReturnValue();
        if (v instanceof Integer i) {
            cir.setReturnValue((T) (Integer) Math.max(1, (int) Math.round(i / NastaroptiClient.zoomFactor)));
        }
    }
}
