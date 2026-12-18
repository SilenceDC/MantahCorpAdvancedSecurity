package com.mantahcorp.technology.mixin;

import com.mantahcorp.technology.client.climate.ClientDomeState;
import com.mantahcorp.technology.client.climate.ClimateRender;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Leave the vanilla sky intact. Only adjust cloud brightness inside the dome.
 * Client only. With no dome known, or outside a dome, the vanilla value is returned unchanged.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "getCloudColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void mantahcorp$cloudColor(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (!ClientDomeState.hasAnyDome()) {
            return;
        }
        cir.setReturnValue(ClimateRender.cloudColor((ClientLevel) (Object) this, cir.getReturnValue(), partialTick));
    }
}
