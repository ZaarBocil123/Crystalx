package com.nastaropti.mixin;

import com.nastaropti.NastaroptiClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    private boolean thirdPerson;

    @Inject(method = "update", at = @At("RETURN"))
    private void nastaropti$freecam(BlockView area, Entity focusedEntity, boolean tp, boolean inverseView, float tickDelta, CallbackInfo ci) {
        if (!NastaroptiClient.freecam) return;
        double x = MathHelper.lerp(tickDelta, NastaroptiClient.pfx, NastaroptiClient.fx);
        double y = MathHelper.lerp(tickDelta, NastaroptiClient.pfy, NastaroptiClient.fy);
        double z = MathHelper.lerp(tickDelta, NastaroptiClient.pfz, NastaroptiClient.fz);
        this.setPos(x, y, z);
        this.setRotation(NastaroptiClient.fyaw, NastaroptiClient.fpitch);
        this.thirdPerson = true;
    }
}
