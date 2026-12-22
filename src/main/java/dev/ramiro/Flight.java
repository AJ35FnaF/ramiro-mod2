package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Creative-style flight; the client adds the missile boost, the server handles impacts. */
public final class Flight {
    private static final String TAG = "ramiro_flight";
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static final Map<UUID, Integer> HIT_AGAIN = new HashMap<>();
    private static final Map<UUID, Integer> GRACE = new HashMap<>();

    static void toggle(ServerPlayer p) {
        if (LAST.containsKey(p.getUUID())) {
            stop(p);
            return;
        }
        p.addTag(TAG);
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Abilities.push(p, 0, 0.6, 0);
        LAST.put(p.getUUID(), p.position());
        ServerPlayNetworking.send(p, new Payloads.Effect(Payloads.FLIGHT, 1));
        Fx.sound(p, Fx.vanilla("entity.firework_rocket.launch"), 2.0F, 0.6F);
    }

    /** Also used on join, to clear flight left over from a restart. */
    static void stop(ServerPlayer p) {
        boolean had = LAST.remove(p.getUUID()) != null;
        if (!p.removeTag(TAG) && !had) return;
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            GRACE.put(p.getUUID(), p.level().getServer().getTickCount() + 200); // soft landing
        }
        ServerPlayNetworking.send(p, new Payloads.Effect(Payloads.FLIGHT, 0));
    }

    static boolean safe(UUID id, int now) {
        return LAST.containsKey(id) || GRACE.getOrDefault(id, 0) > now;
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        for (var entry : LAST.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
            if (p == null) continue;
            Vec3 previous = entry.getValue();
            entry.setValue(p.position());
            double speed = p.position().distanceTo(previous);
            if (!p.getAbilities().flying || speed < 0.9 || speed > 10) continue;

            ServerLevel level = (ServerLevel) p.level();
            level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.8, p.getZ(), 4, 0.15, 0.15, 0.15, 0.01);
            level.sendParticles(ParticleTypes.END_ROD, previous.x, previous.y + 0.8, previous.z, 2, 0.1, 0.1, 0.1, 0.02);
            Vec3 dir = p.position().subtract(previous).normalize();
            // sweep the whole path of this tick so fast flight cannot skip over a target
            var path = p.getBoundingBox().expandTowards(previous.subtract(p.position())).inflate(0.8);
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, path, e -> Targeting.valid(p, e))) {
                if (HIT_AGAIN.getOrDefault(t.getUUID(), 0) > now) continue;
                HIT_AGAIN.put(t.getUUID(), now + 20);
                t.hurtServer(level, Abilities.source(level, Abilities.RAM, p), 4.0F);
                Abilities.push(t, dir.x * 2.0, 0.7, dir.z * 2.0);
                level.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY() + 1, t.getZ(), 2, 0.3, 0.3, 0.3, 0);
                Fx.sound(t, Fx.vanilla("entity.generic.explode"), 1.5F, 1.4F);
            }
        }
    }

    static void forget(UUID id) {
        LAST.remove(id);
    }

    static void reset() {
        LAST.clear();
        HIT_AGAIN.clear();
        GRACE.clear();
    }
}
