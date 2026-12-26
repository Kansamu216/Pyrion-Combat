package dev.kansamu.pyrioncombat;

import io.netty.buffer.ByteBuf;
import java.util.function.Predicate;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = PyrionCombat.ID)
final class CombatNetwork {
    static final int OPTIONS = 0, ROLL = 1, WATER_DODGE = 2, AIR = 3, COUNTER = 4;

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PyrionCombat.ID, path));
    }

    record Preferences(int flags) implements CustomPacketPayload {
        static final Type<Preferences> TYPE = id("preferences");
        static final StreamCodec<ByteBuf, Preferences> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Preferences::flags, Preferences::new);
        public Type<Preferences> type() { return TYPE; }
    }

    record Request(int keys) implements CustomPacketPayload {
        static final int BRAKE = 128;
        static final Type<Request> TYPE = id("step");
        static final StreamCodec<ByteBuf, Request> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Request::keys, Request::new);
        public Type<Request> type() { return TYPE; }
    }

    record Feedback(int action, int value, float x, float z) implements CustomPacketPayload {
        static final Type<Feedback> TYPE = id("feedback");
        static final StreamCodec<ByteBuf, Feedback> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Feedback::action, ByteBufCodecs.VAR_INT, Feedback::value,
                ByteBufCodecs.FLOAT, Feedback::x, ByteBufCodecs.FLOAT, Feedback::z, Feedback::new);
        public Type<Feedback> type() { return TYPE; }
    }

    record GuardFeedback(int result, int window, float multiplier, boolean riposte) implements CustomPacketPayload {
        static final Type<GuardFeedback> TYPE = id("guard_feedback");
        static final StreamCodec<ByteBuf, GuardFeedback> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GuardFeedback::result, ByteBufCodecs.VAR_INT, GuardFeedback::window,
                ByteBufCodecs.FLOAT, GuardFeedback::multiplier, ByteBufCodecs.BOOL, GuardFeedback::riposte,
                GuardFeedback::new);
        public Type<GuardFeedback> type() { return TYPE; }
    }

    // Client and server use the world's game time. No per-tick regeneration packets.
    record Gauge(Stamina stamina, int spent, boolean denied) implements CustomPacketPayload {
        static final Type<Gauge> TYPE = id("stamina");
        private static final StreamCodec<ByteBuf, Stamina> SNAPSHOT = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Stamina::points, ByteBufCodecs.VAR_LONG, Stamina::resumeAt, Stamina::new);
        static final StreamCodec<ByteBuf, Gauge> CODEC = StreamCodec.composite(
                SNAPSHOT, Gauge::stamina, ByteBufCodecs.VAR_INT, Gauge::spent,
                ByteBufCodecs.BOOL, Gauge::denied, Gauge::new);
        public Type<Gauge> type() { return TYPE; }
    }

    // New, optional channels. A peer with only the original four keeps its dodge and guard.
    record Input(int sequence, int button) implements CustomPacketPayload {
        static final int PRESS=1, RELEASE=2, CANCEL=3;
        static final Type<Input> TYPE=id("technique");
        static final StreamCodec<ByteBuf,Input> CODEC=StreamCodec.composite(
                ByteBufCodecs.VAR_INT,Input::sequence,ByteBufCodecs.VAR_INT,Input::button,Input::new);
        public Type<Input> type() { return TYPE; }
    }

    record Motion(int actor, int move, long start, int recovery) implements CustomPacketPayload {
        static final Type<Motion> TYPE=id("motion");
        static final StreamCodec<ByteBuf,Motion> CODEC=StreamCodec.composite(
                ByteBufCodecs.VAR_INT,Motion::actor,ByteBufCodecs.VAR_INT,Motion::move,
                ByteBufCodecs.VAR_LONG,Motion::start,ByteBufCodecs.VAR_INT,Motion::recovery,Motion::new);
        public Type<Motion> type() { return TYPE; }
    }

    record ImpactFeedback(int actor, int target, int phase, String feedbackId,
            boolean landed, float damage) implements CustomPacketPayload {
        static final Type<ImpactFeedback> TYPE=id("impact");
        static final StreamCodec<ByteBuf,ImpactFeedback> CODEC=StreamCodec.composite(
                ByteBufCodecs.VAR_INT,ImpactFeedback::actor,ByteBufCodecs.VAR_INT,ImpactFeedback::target,
                ByteBufCodecs.VAR_INT,ImpactFeedback::phase,ByteBufCodecs.STRING_UTF8,ImpactFeedback::feedbackId,
                ByteBufCodecs.BOOL,ImpactFeedback::landed,ByteBufCodecs.FLOAT,ImpactFeedback::damage,
                ImpactFeedback::new);
        public Type<ImpactFeedback> type() { return TYPE; }
    }

    static int negotiated(int flags, Predicate<ResourceLocation> available) {
        if (!complete(available)) return 0;
        return available.test(Input.TYPE.id()) && available.test(Motion.TYPE.id())
                ? flags : flags & ~PyrionCombat.ATTACK;
    }

    static boolean complete(Predicate<ResourceLocation> available) {
        return available.test(Preferences.TYPE.id()) && available.test(Request.TYPE.id())
                && available.test(Feedback.TYPE.id()) && available.test(Gauge.TYPE.id());
    }

    static boolean supports(ICommonPacketListener connection) {
        return connection != null && complete(connection::hasChannel);
    }

    @SubscribeEvent
    static void network(RegisterPayloadHandlersEvent event) {
        var registry = event.registrar("1").optional();
        registry.playToServer(Preferences.TYPE, Preferences.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player && supports(player.connection)
                    && (request.flags() & ~PyrionCombat.ALL) == 0) {
                int flags = negotiated(request.flags(),player.connection::hasChannel);
                CombatStep.configure(player, flags);
                send(player, new Feedback(OPTIONS, flags & PyrionCombat.allowed(), 0, 0));
            }
        });
        registry.playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player && supports(player.connection)) {
                if (request.keys() == Request.BRAKE) CombatStep.brake(player);
                else CombatStep.attempt(player, request.keys());
            }
        });
        registry.playToServer(Input.TYPE, Input.CODEC, (input, context) -> {
            if (context.player() instanceof ServerPlayer player && CombatStep.enabled(player,PyrionCombat.ATTACK))
                CombatAttack.input(player,input);
        });
        registry.playToClient(Motion.TYPE, Motion.CODEC,
                (motion, context) -> CombatAttackClient.receive(motion));
        registry.playToClient(ImpactFeedback.TYPE, ImpactFeedback.CODEC,
                (impact, context) -> CombatAttackClient.receive(impact));
        registry.playToClient(Feedback.TYPE, Feedback.CODEC,
                (feedback, context) -> CombatStepClient.receive(feedback));
        registry.playToClient(GuardFeedback.TYPE, GuardFeedback.CODEC,
                (feedback, context) -> CombatStepClient.receive(feedback));
        registry.playToClient(Gauge.TYPE, Gauge.CODEC,
                (gauge, context) -> CombatStepClient.receive(gauge));
    }

    static void animate(Player player, AttackMove move, int recovery) {
        if (!(player instanceof ServerPlayer server) || server.isFakePlayer()) return;
        var motion = new Motion(player.getId(),move.ordinal(),player.level().getGameTime(),recovery);
        if (server.connection.hasChannel(Motion.TYPE)) server.connection.send(motion);
        if (move.cost==0) return;
        for (var observer : server.serverLevel().players()) {
            if (observer!=player && observer.distanceToSqr(player)<=48*48 && !player.isInvisibleTo(observer)
                    && CombatStep.enabled(observer,PyrionCombat.ATTACK) && observer.connection.hasChannel(Motion.TYPE))
                observer.connection.send(motion);
        }
    }

    static void impact(Player player, CombatImpact impact) {
        if (!(player instanceof ServerPlayer server) || server.isFakePlayer()
                || !server.connection.hasChannel(ImpactFeedback.TYPE)) return;
        int target = impact.target() == null ? -1 : impact.target().getId();
        var feedback = new ImpactFeedback(player.getId(), target, impact.phase().ordinal(),
                impact.feedbackId(), impact.landed(), impact.damage());
        server.connection.send(feedback);
        for (var observer : server.serverLevel().players()) {
            if (observer!=player && observer.distanceToSqr(player)<=48*48 && !player.isInvisibleTo(observer)
                    && CombatStep.enabled(observer,PyrionCombat.ATTACK)
                    && observer.connection.hasChannel(ImpactFeedback.TYPE)) observer.connection.send(feedback);
        }
    }

    static void send(Player player, CustomPacketPayload feedback) {
        if (player instanceof ServerPlayer server && !server.isFakePlayer() && supports(server.connection)
                && (feedback.type() != GuardFeedback.TYPE || server.connection.hasChannel(GuardFeedback.TYPE)))
            server.connection.send(feedback);
    }
}
