package dev.ramiro.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.ramiro.RamiroMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.UUID;

public final class SkinOverride {
    private static final Logger LOGGER = LoggerFactory.getLogger("ramiro");
    private static final String SKIN_PATH = "textures/entity/ramiro_skin.png";
    private static final ClientAsset.ResourceTexture BODY =
            new ClientAsset.ResourceTexture(RamiroMod.id(SKIN_PATH));
    private static PlayerModelType model = PlayerModelType.WIDE;
    private static boolean loaded = false;

    public static PlayerSkin apply(UUID id, PlayerSkin original) {
        if (!ClientState.RAMIROS.contains(id)) return original;
        return new PlayerSkin(BODY, original.cape(), original.elytra(), model, original.secure());
    }

    static boolean isSkinLoaded() {
        return loaded;
    }

    /** Slim skins leave pixel (54,20) transparent. */
    static void refreshModel(Minecraft mc) {
        var resource = mc.getResourceManager().getResource(RamiroMod.id(SKIN_PATH));
        if (resource.isEmpty()) {
            loaded = false;
            LOGGER.warn("No se encontro la textura {} en el ResourceManager", SKIN_PATH);
            return;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            boolean slim = image.getWidth() == 64 && image.getHeight() == 64 && (image.getPixel(54, 20) >>> 24) == 0;
            model = slim ? PlayerModelType.SLIM : PlayerModelType.WIDE;
            loaded = true;
        } catch (Exception e) {
            loaded = false;
            LOGGER.warn("Error leyendo {} para detectar modelo slim/wide", SKIN_PATH, e);
            model = PlayerModelType.WIDE;
        }
    }
}
