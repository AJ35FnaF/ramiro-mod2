package dev.ramiro.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.ramiro.RamiroMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.InputStream;
import java.util.UUID;

public final class SkinOverride {
    private static final ClientAsset.ResourceTexture BODY =
            new ClientAsset.ResourceTexture(RamiroMod.id("entity/ramiro_skin"));
    private static PlayerModelType model = PlayerModelType.WIDE;

    public static PlayerSkin apply(UUID id, PlayerSkin original) {
        if (!ClientState.RAMIROS.contains(id)) return original;
        return new PlayerSkin(BODY, original.cape(), original.elytra(), model, original.secure());
    }

    /** Slim skins leave pixel (54,20) transparent. */
    static void refreshModel(Minecraft mc) {
        var resource = mc.getResourceManager().getResource(RamiroMod.id("textures/entity/ramiro_skin.png"));
        if (resource.isEmpty()) return;
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            boolean slim = image.getWidth() == 64 && image.getHeight() == 64 && (image.getPixel(54, 20) >>> 24) == 0;
            model = slim ? PlayerModelType.SLIM : PlayerModelType.WIDE;
        } catch (Exception e) {
            model = PlayerModelType.WIDE;
        }
    }
}
