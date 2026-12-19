package com.mantahcorp.technology.client;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.slf4j.Logger;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Base64;

/**
 * Registers the BRAD and drone textures. They ship as small base64 text files (a PNG encoded as text)
 * and are decoded into dynamic textures whenever resources load, so the texture images are part of the
 * mod's text resources. While they are not ready the models fall back to the old PNG textures.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ProceduralTextures {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final ResourceLocation BRAD = id("textures/entity/brad_x_dyn.png");
    public static final ResourceLocation BRAD_GLOW = id("textures/entity/brad_x_dyn_glow.png");
    public static final ResourceLocation DRONE = id("textures/entity/containment_drone_dyn.png");
    public static final ResourceLocation DRONE_GLOW = id("textures/entity/containment_drone_dyn_glow.png");

    private static volatile boolean ready;

    private ProceduralTextures() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, path);
    }

    public static boolean ready() {
        return ready;
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) ProceduralTextures::load);
    }

    private static void load(ResourceManager manager) {
        boolean ok = register(manager, BRAD, "textures/entity/brad_x_atlas.b64");
        ok &= register(manager, BRAD_GLOW, "textures/entity/brad_x_glow.b64");
        ok &= register(manager, DRONE, "textures/entity/containment_drone_atlas.b64");
        ok &= register(manager, DRONE_GLOW, "textures/entity/containment_drone_glow.b64");
        ready = ok;
    }

    private static boolean register(ResourceManager manager, ResourceLocation target, String path) {
        try (InputStream in = manager.open(id(path))) {
            byte[] png = Base64.getMimeDecoder().decode(in.readAllBytes());
            NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
            Minecraft.getInstance().getTextureManager().register(target, new DynamicTexture(image));
            return true;
        } catch (Exception exception) {
            LOGGER.error("Could not load texture resource {}", path, exception);
            return false;
        }
    }
}
