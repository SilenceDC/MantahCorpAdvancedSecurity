package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Rain and snow inside a dome. Vanilla draws precipitation only under open sky, so a glass dome gets
 * none. This spawns a bounded number of ordinary vanilla particles near the player, only under the
 * dome's roof, only while inside a dome whose climate is on, and fewer when the particle setting is
 * lowered. It does nothing outside a dome and never changes the real weather.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class ClimateEffects {
    private ClimateEffects() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ClientDomeState.hasAnyDome()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || minecraft.isPaused()) {
            return;
        }
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (dome == null || ClientDomeState.climateWeight() < 0.6 || !ClientDomeState.enabled("particles")) {
            return;
        }
        double rain = ClientDomeState.rainNow();
        if (rain < 0.05) {
            return;
        }
        ParticleStatus status = minecraft.options.particles().get();
        double density = status == ParticleStatus.ALL ? 1.0 : status == ParticleStatus.DECREASED ? 0.5 : 0.2;
        int count = (int) Math.round(rain * 28.0 * density);
        boolean snow = dome.preset().snow;
        DomeShape shape = dome.shape();
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = Math.sqrt(random.nextDouble()) * 14.0;
            double x = player.getX() + Math.cos(angle) * distance;
            double z = player.getZ() + Math.sin(angle) * distance;
            double ceiling = shape.ceilingAt(x, z);
            if (Double.isNaN(ceiling)) {
                continue;
            }
            double y = Math.min(ceiling - 0.8, player.getY() + 12.0) - random.nextDouble() * 2.0;
            if (y <= shape.cy() + 1.0) {
                continue;
            }
            if (snow) {
                level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0.0, -0.05, 0.0);
            } else {
                level.addParticle(ParticleTypes.FALLING_WATER, x, y, z, 0.0, 0.0, 0.0);
            }
        }
    }
}
