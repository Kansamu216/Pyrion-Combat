package dev.kansamu.pyrioncombat;

import dev.kansamu.pyrion.BossCombat;

/** Reserve during hurt so a nested melee event cannot consume the same counter. */
final class Counter {
    private final BossCombat.Duel duel;
    private final long start, end;
    private boolean pending, spent;

    Counter(BossCombat.Duel duel, long start, int duration) {
        this.duel = duel;
        this.start = start;
        end = start + duration;
    }

    static int duration(float recovery) {
        return Math.clamp((int)Math.ceil(recovery) + 8, 18, 32);
    }

    boolean active(long now) { return !spent && now >= start && now < end; }

    boolean reserve(BossCombat.Duel target, long now) {
        if (target != duel || pending || !active(now)) return false;
        pending = true;
        return true;
    }

    void finish(boolean landed) {
        if (pending && landed) spent = true;
        pending = false;
    }
}
