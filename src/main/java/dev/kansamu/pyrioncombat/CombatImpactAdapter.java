package dev.kansamu.pyrioncombat;

import java.util.EnumMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Small server-side bridge for encounter AI, skill rules and effect engines.
 * Listeners receive the same immutable result and may be registered independently.
 */
public final class CombatImpactAdapter {
    public enum Channel { BOSS_AI, SKILL, EFFECT }

    @FunctionalInterface
    public interface Listener {
        void onImpact(CombatImpact impact);
    }

    private static final EnumMap<Channel, CopyOnWriteArrayList<Listener>> LISTENERS = new EnumMap<>(Channel.class);

    static {
        for (var channel : Channel.values()) LISTENERS.put(channel, new CopyOnWriteArrayList<>());
    }

    private CombatImpactAdapter() {}

    public static boolean register(Channel channel, Listener listener) {
        return channel != null && listener != null && LISTENERS.get(channel).addIfAbsent(listener);
    }

    public static boolean unregister(Channel channel, Listener listener) {
        return channel != null && listener != null && LISTENERS.get(channel).remove(listener);
    }

    static int listenerCount(Channel channel) {
        return channel == null ? 0 : LISTENERS.get(channel).size();
    }

    static void publish(CombatImpact impact) {
        if (impact == null || impact.attacker() == null || impact.attacker().level().isClientSide) return;
        for (var channel : Channel.values()) {
            for (var listener : LISTENERS.get(channel)) {
                try {
                    listener.onImpact(impact);
                } catch (RuntimeException ignored) {
                    // An optional adapter must not interrupt authoritative damage resolution.
                }
            }
        }
    }
}
