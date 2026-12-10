package id.kult.client.mixin;

import id.kult.client.KultClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void kult$zoom(CallbackInfoReturnable<Float> cir) {
        if (KultClient.zooming) cir.setReturnValue(cir.getReturnValue() / 4f);
    }
}
