package dev.ramiro;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.*;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class RamiroMod implements ModInitializer {
    public static final String ID = "ramiro";
    /** Must match the sprite list in the resource pack. */
    public static final String[] SYMBOLS = {"phi", "pi", "e", "spiral", "sum", "euler",
            "0", "1", "2", "3", "4", "5", "6", "7", "8", "9",
            "sqrt", "integral", "infinity", "delta", "lambda", "theta", "plus", "minus", "times", "divide",
            "equals", "notequal", "squared", "log", "sierpinski", "hexagon", "koch", "square"};
    public static final List<SimpleParticleType> MATH = new ArrayList<>();
    public static final SoundEvent WHISTLE = event("whistle");
    public static final SoundEvent COLD_SNAP = event("cold_snap");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(ID, name));
    }

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.SOUND_EVENT, id("whistle"), WHISTLE);
        Registry.register(BuiltInRegistries.SOUND_EVENT, id("cold_snap"), COLD_SNAP);
        for (String s : SYMBOLS) {
            SimpleParticleType type = FabricParticleTypes.simple();
            Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("math_" + s), type);
            MATH.add(type);
        }
        AbilityBooks.register();
        Payloads.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> RamiroCommand.register(dispatcher));

        ServerPlayNetworking.registerGlobalReceiver(Payloads.Cast.TYPE,
                (payload, ctx) -> Abilities.cast(ctx.player(), payload.offhand()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Answer.TYPE,
                (payload, ctx) -> Exams.answer(ctx.player(), payload.text()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Equip.TYPE, (payload, ctx) -> {
            Ability ability = Ability.byIndex(payload.ability());
            if (ability != null && Roles.isRamiro(ctx.player())) AbilityBooks.equip(ctx.player(), ability, payload.offhand());
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            Flight.stop(handler.getPlayer());
            sender.sendPacket(rolePayload(server));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Flight.forget(handler.getPlayer().getUUID()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            var stop = new Payloads.Dismantle(newPlayer.getId(), 0, 0);
            PlayerLookup.all(newPlayer.level().getServer()).forEach(p -> ServerPlayNetworking.send(p, stop));
            Flight.forget(newPlayer.getUUID());
            Stats.apply(newPlayer, Roles.isRamiro(newPlayer));
            if (Roles.isRamiro(newPlayer)) newPlayer.setHealth(newPlayer.getMaxHealth());
        });

        lockdownEvents();
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(RamiroMod::allowDamage);
        ServerEntityEvents.ENTITY_LOAD.register(AbilityBooks::onEntityLoad);

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            RoleState roles = RoleState.get(server);
            boolean second = server.getTickCount() % 20 == 0;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                boolean ramiro = roles.has(p.getUUID());
                if (ramiro || second) AbilityBooks.reconcile(p, ramiro);
                if (second) Stats.apply(p, ramiro);
            }
            AbilityBooks.tickStrays();
            Sequences.tick(server);
            Seismic.tick(server);
            Flight.tick(server);
            Exams.tick(server);
            Shadows.tick(server);
            Abilities.tickLaunched(server);
        });
        ServerLifecycleEvents.SERVER_STARTED.register(Shadows::clearAll);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Sequences.reset();
            Seismic.reset();
            Flight.reset();
            Exams.reset();
            Shadows.reset();
            Abilities.reset();
        });
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (source.getEntity() != null && Sequences.isTarget(source.getEntity().getUUID())) return false;
        boolean fall = source.is(DamageTypeTags.IS_FALL);
        if (fall && Abilities.isLaunched(entity.getUUID())) return false;
        if (entity instanceof ServerPlayer p && (fall || source.is(DamageTypes.FLY_INTO_WALL))) {
            int now = p.level().getServer().getTickCount();
            return !Flight.safe(p.getUUID(), now) && !Seismic.safe(p.getUUID(), now);
        }
        return true;
    }

    private static boolean locked(Player player, Level level) {
        return !level.isClientSide() && Sequences.isTarget(player.getUUID());
    }

    private static boolean holdsBook(Player player) {
        return AbilityBooks.isBook(player.getMainHandItem()) || AbilityBooks.isBook(player.getOffhandItem());
    }

    private static InteractionResult failIf(boolean fail) {
        return fail ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    private static void lockdownEvents() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                failIf(locked(player, level) || AbilityBooks.isBook(player.getMainHandItem())));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> failIf(locked(player, level)));
        UseItemCallback.EVENT.register((player, level, hand) -> failIf(locked(player, level)));
        // books must not go into item frames, armor stands or decorated pots
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                failIf(locked(player, level) || AbilityBooks.isBook(player.getItemInHand(hand))));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            boolean pot = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath().equals("decorated_pot");
            return failIf(locked(player, level) || (pot && holdsBook(player)));
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) ->
                !locked(player, level) && !AbilityBooks.isBook(player.getMainHandItem()));
    }

    static Payloads.RoleSync rolePayload(MinecraftServer server) {
        return new Payloads.RoleSync(RoleState.get(server).all());
    }
}
