package com.mantahcorp.technology.mixin;

import com.mantahcorp.technology.client.climate.ClientDomeState;
import com.mantahcorp.technology.client.climate.ClimateRender;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Raises or lowers the rain and thunder level the client sees while the camera is inside a dome, so
 * the sky and clouds darken for dome weather. Loaded on the client only, and does nothing for
 * server-side levels (including the integrated server's) or when no dome is known. The real weather
 * of the world is never changed.
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void mantahcorp$rainLevel(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!((Level) (Object) this).isClientSide || !ClientDomeState.hasAnyDome()) {
            return;
        }
        cir.setReturnValue(ClimateRender.rainLevel(cir.getReturnValueF()));
    }

    @Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void mantahcorp$thunderLevel(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!((Level) (Object) this).isClientSide || !ClientDomeState.hasAnyDome()) {
            return;
        }
        cir.setReturnValue(ClimateRender.thunderLevel(cir.getReturnValueF()));
    }
}
