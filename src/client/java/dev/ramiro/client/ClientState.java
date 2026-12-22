package dev.ramiro.client;

import dev.ramiro.Ability;
import dev.ramiro.AbilityBook;
import dev.ramiro.Payloads;
import dev.ramiro.RamiroMod;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class ClientState {
    public static final class Effect {
        public final int mode, duration;
        public int age;
        Effect(int mode, int duration) { this.mode = mode; this.duration = duration; }
    }

    public static final Set<UUID> RAMIROS = new HashSet<>();
    public static final Map<Integer, Effect> EFFECTS = new HashMap<>();
    static final int[] COOLDOWN = new int[Ability.values().length];
    static int flash, haze, lock, correct, wrong, ticks, difficulty;
    static boolean flight;
    static String question = "";
    private static final int[] CAST_DELAY = new int[2];
    private static final Random RANDOM = new Random();

    static void roles(List<UUID> players) {
        RAMIROS.clear();
        RAMIROS.addAll(players);
        SkinOverride.refreshModel(Minecraft.getInstance());
    }

    public static boolean isLocked() {
        return lock > 0;
    }

    static void effect(int kind, int value) {
        switch (kind) {
            case Payloads.FLASH -> flash = value;
            case Payloads.HAZE -> haze = value;
            case Payloads.LOCK -> {
                lock = value;
                if (value > 0) Minecraft.getInstance().gui.setScreen(null);
            }
            case Payloads.CORRECT -> correct = value;
            case Payloads.WRONG -> wrong = value;
            case Payloads.FLIGHT -> flight = value != 0;
            default -> { }
        }
    }

    static void cooldown(int ability, int value) {
        if (ability >= 0 && ability < COOLDOWN.length) COOLDOWN[ability] = value;
    }

    static void question(int newDifficulty, String text) {
        difficulty = newDifficulty;
        question = text;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof ExamScreen) mc.gui.setScreen(text.isEmpty() ? null : new ExamScreen());
    }

    static void dismantle(int id, int mode, int duration) {
        if (duration <= 0) EFFECTS.remove(id);
        else EFFECTS.put(id, new Effect(mode, duration));
    }

    static boolean localIsRamiro(Minecraft mc) {
        return mc.player != null && RAMIROS.contains(mc.player.getUUID());
    }

    static void tick(Minecraft mc) {
        ticks++;
        for (int i = 0; i < COOLDOWN.length; i++) if (COOLDOWN[i] > 0) COOLDOWN[i]--;
        for (int i = 0; i < 2; i++) if (CAST_DELAY[i] > 0) CAST_DELAY[i]--;
        if (flash > 0) flash--;
        if (haze > 0) haze--;
        if (lock > 0) lock--;
        if (correct > 0) correct--;
        if (wrong > 0) wrong--;
        if (mc.level == null || mc.player == null) return;
        if (ticks % 40 == 0) SkinOverride.refreshModel(mc);
        if (!question.isEmpty() && mc.gui.screen() == null) mc.gui.setScreen(new ExamScreen());
        missile(mc);
        if (ticks % 3 == 0) auras(mc);

        EFFECTS.entrySet().removeIf(entry -> {
            Effect effect = entry.getValue();
            effect.age++;
            Entity entity = mc.level.getEntity(entry.getKey());
            boolean survived = entity instanceof LivingEntity living && living.isAlive()
                    && effect.age > effect.duration + 5;
            return entity == null || survived || effect.age > effect.duration + 60;
        });
    }

    /** Client-authoritative boost: hold the sprint key while flying. */
    private static void missile(Minecraft mc) {
        if (!flight || !localIsRamiro(mc) || !mc.player.getAbilities().flying
                || mc.gui.screen() != null || !mc.options.keySprint.isDown()) return;
        Vec3 look = mc.player.getLookAngle();
        mc.player.setDeltaMovement(look.scale(1.8));
        for (int i = 0; i < 3; i++) {
            mc.level.addParticle(ParticleTypes.CLOUD,
                    mc.player.getX() - look.x * (2 + i), mc.player.getY() + 0.6 - look.y * (2 + i),
                    mc.player.getZ() - look.z * (2 + i), 0, 0, 0);
        }
    }

    private static void auras(Minecraft mc) {
        for (UUID id : RAMIROS) {
            Player p = mc.level.getPlayerByUUID(id);
            if (p == null || !p.isAlive() || p.isInvisible()) continue;
            double angle = ticks * 0.17 + RANDOM.nextDouble() * 6.28;
            // wider and lower around yourself, so it does not cover the view
            boolean self = p == mc.player;
            double radius = self ? 1.8 : 1.0, height = RANDOM.nextDouble() * (self ? 1.0 : 2.1);
            mc.level.addParticle(RamiroMod.MATH.get(RANDOM.nextInt(RamiroMod.MATH.size())),
                    p.getX() + Math.cos(angle) * radius, p.getY() + height, p.getZ() + Math.sin(angle) * radius,
                    -Math.sin(angle) * 0.03, 0.02, Math.cos(angle) * 0.03);
        }
    }

    private static boolean usable(Minecraft mc) {
        if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
        var state = mc.level.getBlockState(pos);
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return state.hasBlockEntity() || name.endsWith("door") || name.endsWith("button")
                || name.equals("lever") || name.endsWith("gate") || name.endsWith("table");
    }

    /**
     * Left click casts the main-hand book. Right click casts the off-hand book (when the main hand
     * is empty, holds a book, or you sneak), otherwise the main-hand book.
     * Returns true when the click was consumed.
     */
    public static boolean tryCast(Minecraft mc, boolean leftClick) {
        if (!localIsRamiro(mc) || mc.level == null) return false;
        boolean mainBook = mc.player.getMainHandItem().getItem() instanceof AbilityBook;
        boolean offBook = mc.player.getOffhandItem().getItem() instanceof AbilityBook;
        boolean offhand;
        if (leftClick) {
            if (!mainBook) return false;
            offhand = false;
        } else {
            if (!mc.player.isShiftKeyDown() && usable(mc)) return false;
            if (offBook && (mainBook || mc.player.getMainHandItem().isEmpty() || mc.player.isShiftKeyDown())) offhand = true;
            else if (mainBook) offhand = false;
            else return false;
        }
        int hand = offhand ? 1 : 0;
        if (CAST_DELAY[hand] == 0) {
            CAST_DELAY[hand] = 5;
            ClientPlayNetworking.send(new Payloads.Cast(offhand));
        }
        return true;
    }

    static void reset() {
        RAMIROS.clear();
        EFFECTS.clear();
        Arrays.fill(COOLDOWN, 0);
        flash = haze = lock = correct = wrong = 0;
        flight = false;
        question = "";
    }
}
