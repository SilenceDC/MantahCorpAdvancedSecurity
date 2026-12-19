package com.mantahcorp.technology.mixin;

import com.mantahcorp.technology.client.climate.ClientDomeState;
import com.mantahcorp.technology.client.climate.ClimateRender;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Experimental, off by default (/domedebug input particlerain on). Raises the rain and thunder level the
 * client sees while the camera is inside a dome, so that a weather mod such as Particle Rain, which
 * reads the game's weather state, draws its effects inside the dome. Client only, never touches
 * server-side levels, and the world's real weather is never changed.
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void mantahcorp$rainLevel(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!((Level) (Object) this).isClientSide || !ClientDomeState.hasAnyDome() || !ClientDomeState.enabled("particlerain")) {
            return;
        }
        cir.setReturnValue(ClimateRender.rainLevel(cir.getReturnValueF()));
    }

    @Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void mantahcorp$thunderLevel(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!((Level) (Object) this).isClientSide || !ClientDomeState.hasAnyDome() || !ClientDomeState.enabled("particlerain")) {
            return;
        }
        cir.setReturnValue(ClimateRender.thunderLevel(cir.getReturnValueF()));
    }
}
