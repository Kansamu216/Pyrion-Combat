package dev.kansamu.pyrioncombat;

/** Reserve during hurt so a nested melee event cannot consume the same counter. */
final class Counter {
    // Encounter identity is opaque and changes on reset.
    private final Object duel;
    private final long start, end;
    private boolean pending, spent;

    Counter(Object duel, long start, int duration) {
        this.duel = duel;
        this.start = start;
        end = start + duration;
    }

    static int duration(float recovery) {
        return Math.clamp((int)Math.ceil(recovery) + 8, 18, 32);
    }

    boolean active(long now) { return !spent && now >= start && now < end; }

    boolean reserve(Object target, long now) {
        if (target != duel || pending || !active(now)) return false;
        pending = true;
        return true;
    }

    void finish(boolean landed) {
        if (pending && landed) spent = true;
        pending = false;
    }
}
