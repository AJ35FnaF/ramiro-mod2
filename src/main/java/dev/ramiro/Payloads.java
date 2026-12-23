package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.UUID;

public final class Payloads {
    public static final int FLASH = 0, HAZE = 1, LOCK = 2, CORRECT = 3, WRONG = 4, FLIGHT = 5;

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(RamiroMod.id(name));
    }

    public record RoleSync(List<UUID> players) implements CustomPacketPayload {
        public static final Type<RoleSync> TYPE = Payloads.type("roles");
        static final StreamCodec<RegistryFriendlyByteBuf, RoleSync> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), RoleSync::players, RoleSync::new);
        public Type<RoleSync> type() { return TYPE; }
    }

    /** Screen effect or client state change; value is usually a duration in ticks. */
    public record Effect(int kind, int value) implements CustomPacketPayload {
        public static final Type<Effect> TYPE = Payloads.type("effect");
        static final StreamCodec<RegistryFriendlyByteBuf, Effect> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Effect::kind, ByteBufCodecs.VAR_INT, Effect::value, Effect::new);
        public Type<Effect> type() { return TYPE; }
    }

    public record Cooldown(int ability, int ticks) implements CustomPacketPayload {
        public static final Type<Cooldown> TYPE = Payloads.type("cooldown");
        static final StreamCodec<RegistryFriendlyByteBuf, Cooldown> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cooldown::ability, ByteBufCodecs.VAR_INT, Cooldown::ticks, Cooldown::new);
        public Type<Cooldown> type() { return TYPE; }
    }

    /** mode 1 = ash, 2 = mathematical; duration 0 = stop. */
    public record Dismantle(int entityId, int mode, int duration) implements CustomPacketPayload {
        public static final Type<Dismantle> TYPE = Payloads.type("dismantle");
        static final StreamCodec<RegistryFriendlyByteBuf, Dismantle> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Dismantle::entityId, ByteBufCodecs.VAR_INT, Dismantle::mode,
                ByteBufCodecs.VAR_INT, Dismantle::duration, Dismantle::new);
        public Type<Dismantle> type() { return TYPE; }
    }

    /** Empty question closes the exam. The answer never leaves the server. */
    public record Question(int difficulty, String text) implements CustomPacketPayload {
        public static final Type<Question> TYPE = Payloads.type("question");
        static final StreamCodec<RegistryFriendlyByteBuf, Question> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Question::difficulty, ByteBufCodecs.STRING_UTF8, Question::text, Question::new);
        public Type<Question> type() { return TYPE; }
    }

    public record Answer(String text) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = Payloads.type("answer");
        static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Answer::text, Answer::new);
        public Type<Answer> type() { return TYPE; }
    }

    public record Equip(int ability, boolean offhand) implements CustomPacketPayload {
        public static final Type<Equip> TYPE = Payloads.type("equip");
        static final StreamCodec<RegistryFriendlyByteBuf, Equip> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Equip::ability, ByteBufCodecs.BOOL, Equip::offhand, Equip::new);
        public Type<Equip> type() { return TYPE; }
    }

    public record Cast(boolean offhand) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = Payloads.type("cast");
        static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Cast::offhand, Cast::new);
        public Type<Cast> type() { return TYPE; }
    }

    static void register() {
        var s2c = PayloadTypeRegistry.clientboundPlay();
        s2c.register(RoleSync.TYPE, RoleSync.CODEC);
        s2c.register(Effect.TYPE, Effect.CODEC);
        s2c.register(Cooldown.TYPE, Cooldown.CODEC);
        s2c.register(Dismantle.TYPE, Dismantle.CODEC);
        s2c.register(Question.TYPE, Question.CODEC);
        var c2s = PayloadTypeRegistry.serverboundPlay();
        c2s.register(Answer.TYPE, Answer.CODEC);
        c2s.register(Equip.TYPE, Equip.CODEC);
        c2s.register(Cast.TYPE, Cast.CODEC);
    }
}
