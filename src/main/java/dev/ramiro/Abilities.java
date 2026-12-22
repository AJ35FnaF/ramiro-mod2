package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class Abilities {
    public static final ResourceKey<DamageType> ERASE = key("erase"), SONIC = key("sonic"), RAM = key("ram"), EXAM = key("exam");

    private static final Map<UUID, Map<Ability, Integer>> READY_AT = new HashMap<>();
    private static final Map<UUID, Launch> LAUNCHED = new HashMap<>();

    private static final class Launch {
        final LivingEntity entity;
        int age, grounded;
        Launch(LivingEntity entity) { this.entity = entity; }
    }

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, RamiroMod.id(name));
    }

    static DamageSource source(ServerLevel level, ResourceKey<DamageType> key, Entity attacker) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key), attacker);
    }

    static void push(LivingEntity t, double x, double y, double z) {
        t.setDeltaMovement(x, y, z);
        t.syncVelocity = true;
        if (t instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
    }

    static void cast(ServerPlayer p, boolean offhand) {
        var held = p.getItemInHand(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(held.getItem() instanceof AbilityBook book) || !Roles.isRamiro(p) || !p.isAlive()
                || p.isSpectator() || Sequences.isTarget(p.getUUID())) return;
        Ability a = book.ability;
        int now = p.level().getServer().getTickCount();
        Map<Ability, Integer> ready = READY_AT.computeIfAbsent(p.getUUID(), k -> new EnumMap<>(Ability.class));
        if (ready.getOrDefault(a, 0) > now) return;

        LivingEntity target = null;
        if (a.reach > 0) {
            target = Targeting.find(p, a.reach);
            if (target == null) return; // a miss costs no cooldown
        }
        switch (a) {
            case DISINTEGRATION -> Sequences.start(p, target, 1, 30);
            case MATH_ELIMINATION -> Sequences.start(p, target, 2, 80);
            case SONIC_PUNCH -> punch(p, target);
            case SONIC_WHISTLE -> whistle(p);
            case SEISMIC_JUMP -> { if (!Seismic.jump(p)) return; }
            case FLIGHT -> Flight.toggle(p);
            case MATH_EXAM -> { if (!(target instanceof ServerPlayer victim) || !Exams.start(p, victim)) return; }
        }
        ready.put(a, now + a.cooldown);
        ServerPlayNetworking.send(p, new Payloads.Cooldown(a.ordinal(), a.cooldown));
    }

    private static void whistle(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        float pitch = 0.75F + level.getRandom().nextFloat() * 0.6F;
        Fx.sound(p, RamiroMod.WHISTLE, 8.0F, pitch); // volume 8 carries about 128 blocks
        for (int i = 1; i <= 4; i++) {
            Fx.ring(level, RamiroMod.MATH.get(level.getRandom().nextInt(RamiroMod.MATH.size())),
                    p.getX(), p.getY() + 1, p.getZ(), i * 2.5, 16 + i * 8);
        }
        level.sendParticles(ParticleTypes.SONIC_BOOM, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);

        for (ServerPlayer other : PlayerLookup.all(level.getServer())) {
            if (Roles.isRamiro(other)) continue;
            ServerPlayNetworking.send(other, new Payloads.Effect(Payloads.FLASH, 40));
            if (other.level() == level && other.distanceTo(p) <= 96) {
                ServerPlayNetworking.send(other, new Payloads.Effect(Payloads.HAZE, 140));
                other.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, false, false));
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(32),
                e -> Targeting.valid(p, e) && !Roles.isRamiro(e))) {
            Vec3 away = e.position().subtract(p.position()).normalize();
            double force = 1.8 * Math.max(0, 1 - e.distanceTo(p) / 32.0);
            push(e, away.x * force, 0.25 + force * 0.3, away.z * force);
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2));
        }
    }

    private static void punch(ServerPlayer p, LivingEntity t) {
        ServerLevel level = (ServerLevel) p.level();
        t.hurtServer(level, source(level, SONIC, p), 8.0F);
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        LAUNCHED.put(t.getUUID(), new Launch(t));
        push(t, flat.x * 3.2, 1.4, flat.z * 3.2);
        level.sendParticles(ParticleTypes.SONIC_BOOM, t.getX(), t.getY() + t.getBbHeight() / 2, t.getZ(), 1, 0, 0, 0, 0);
        Fx.ring(level, ParticleTypes.END_ROD, t.getX(), t.getY() + 0.2, t.getZ(), 0.5, 32);
        Fx.sound(t, Fx.vanilla("entity.warden.sonic_boom"), 1.5F, 1.4F);
    }

    static boolean isLaunched(UUID id) {
        return LAUNCHED.containsKey(id);
    }

    static void tickLaunched(MinecraftServer server) {
        LAUNCHED.values().removeIf(l -> {
            l.age++;
            l.grounded = l.age > 5 && (l.entity.onGround() || l.entity.isInWater()) ? l.grounded + 1 : 0;
            return l.entity.isRemoved() || !l.entity.isAlive() || l.grounded > 2 || l.age > 400;
        });
    }

    static void forget(UUID id) {
        READY_AT.remove(id);
    }

    static void reset() {
        READY_AT.clear();
        LAUNCHED.clear();
    }
}
