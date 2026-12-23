package dev.ramiro;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Leap, then on landing remove the layer underfoot plus a second layer at a random depth (radius 9). */
public final class Seismic {
    private static final int RADIUS = 9;
    private static final Map<UUID, Integer> AIRBORNE = new HashMap<>();
    private static final Map<UUID, Integer> SAFE_UNTIL = new HashMap<>();
    private static final List<Quake> QUAKES = new ArrayList<>();

    private static final class Quake {
        final ServerLevel level;
        final BlockPos center;
        final int depth;
        int ring;
        Quake(ServerLevel level, BlockPos center, int depth) { this.level = level; this.center = center; this.depth = depth; }
    }

    static boolean jump(ServerPlayer p) {
        if (!p.onGround()) return false;
        AIRBORNE.put(p.getUUID(), 0);
        Abilities.push(p, p.getLookAngle().x * 0.6, 1.25, p.getLookAngle().z * 0.6);
        Fx.sound(p, Fx.vanilla("entity.breeze.jump"), 2.0F, 0.7F);
        Fx.ring((ServerLevel) p.level(), ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 0.5, 32);
        return true;
    }

    static boolean safe(UUID id, int now) {
        return AIRBORNE.containsKey(id) || SAFE_UNTIL.getOrDefault(id, 0) > now;
    }

    static void tick(MinecraftServer server) {
        AIRBORNE.entrySet().removeIf(entry -> {
            ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
            int age = entry.getValue() + 1;
            entry.setValue(age);
            if (p == null || !p.isAlive() || age > 200) return true;
            if (age < 6 || !p.onGround()) return false;
            ServerLevel level = (ServerLevel) p.level();
            QUAKES.add(new Quake(level, p.blockPosition().below(), 2 + level.getRandom().nextInt(4)));
            SAFE_UNTIL.put(p.getUUID(), server.getTickCount() + 80);
            Fx.sound(p, Fx.vanilla("entity.generic.explode"), 3.0F, 0.6F);
            level.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY(), p.getZ(), 8, 3, 0.2, 3, 0);
            return true;
        });
        // one ring per tick: a visible shockwave with no lag spike
        QUAKES.removeIf(q -> {
            for (int dx = -q.ring; dx <= q.ring; dx++) {
                for (int dz = -q.ring; dz <= q.ring; dz++) {
                    if ((int) Math.round(Math.sqrt(dx * dx + dz * dz)) != q.ring) continue;
                    crack(q.level, q.center.offset(dx, 0, dz), (dx + dz) % 4 == 0);
                    crack(q.level, q.center.offset(dx, -q.depth, dz), false);
                }
            }
            return ++q.ring > RADIUS;
        });
    }

    private static void crack(ServerLevel level, BlockPos pos, boolean dust) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) return;
        if (dust) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.1);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    static void reset() {
        AIRBORNE.clear();
        SAFE_UNTIL.clear();
        QUAKES.clear();
    }
}
