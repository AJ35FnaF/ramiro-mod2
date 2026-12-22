package dev.ramiro.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ramiro.Payloads;
import dev.ramiro.RamiroMod;
import dev.ramiro.Roles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EndRodParticle;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public class RamiroClient implements ClientModInitializer {
    private boolean skinLoaded = false;

    private static KeyMapping register(String name, String keyName) {
        InputConstants.Key key = InputConstants.getKey(keyName);
        return KeyMappingHelper.registerKeyMapping(
                new KeyMapping(name, key.getType(), key.getValue(), KeyMapping.Category.MISC));
    }

    private void refreshSkin(Minecraft mc) {
        if (mc == null || mc.getResourceManager() == null) return;
        SkinOverride.refreshModel(mc);
        skinLoaded = SkinOverride.isSkinLoaded();
    }

    @Override
    public void onInitializeClient() {
        KeyMapping[] menuKeys = {
                register("key.ramiro.menu", "key.keyboard.equal"),
                register("key.ramiro.menu_numpad", "key.keyboard.keypad.add"),
                register("key.ramiro.menu_es", "key.keyboard.right.bracket")
        };
        Roles.clientCheck = ClientState.RAMIROS::contains;
        RamiroMod.MATH.forEach(type ->
                ParticleProviderRegistry.getInstance().register(type, EndRodParticle.Provider::new));

        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloader(
                RamiroMod.id("skin_reload"),
                (ResourceManagerReloadListener) (ResourceManager manager) ->
                        refreshSkin(Minecraft.getInstance())
        );

        ClientPlayNetworking.registerGlobalReceiver(Payloads.RoleSync.TYPE, (p, ctx) -> {
            ClientState.roles(p.players());
            skinLoaded = false;
            refreshSkin(Minecraft.getInstance());
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Effect.TYPE, (p, ctx) -> ClientState.effect(p.kind(), p.value()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Cooldown.TYPE, (p, ctx) -> ClientState.cooldown(p.ability(), p.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Question.TYPE, (p, ctx) -> ClientState.question(p.difficulty(), p.text()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Dismantle.TYPE,
                (p, ctx) -> ClientState.dismantle(p.entityId(), p.mode(), p.duration()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientState.reset();
            skinLoaded = false;
        });

        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (ClientState.lock > 0) KeyMapping.releaseAll();
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!skinLoaded && mc.level != null) {
                refreshSkin(mc);
            }
            for (KeyMapping key : menuKeys) {
                while (key.consumeClick()) {
                    if (ClientState.localIsRamiro(mc)) mc.gui.setScreen(new AbilityScreen());
                }
            }
            ClientState.tick(mc);
        });
        // 26.4: HudElement receives only the graphics extractor
        HudElementRegistry.addLast(RamiroMod.id("overlay"), graphics -> Overlay.draw(graphics));
    }
}
