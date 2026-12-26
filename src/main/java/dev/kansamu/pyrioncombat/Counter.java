package dev.kansamu.pyrioncombat;

/** Reserve during hurt so a nested melee event cannot consume the same counter. */
final class Counter {
    // Encounter identity is opaque and changes on reset.
    private final Object duel;
    private final long start, end;
    private boolean pending, spent;
    private GuardResult result = GuardResult.SUCCESS;

    Counter(Object duel, long start, int duration) {
        this.duel = duel;
        this.start = start;
        end = start + duration;
    }

    static int duration(float recovery) {
        return Math.clamp((int)Math.ceil(recovery) + 8, 18, 32);
    }

    boolean active(long now) { return !spent && now >= start && now < end; }

    int remaining(long now) { return (int)Math.max(0, end - now); }

    boolean pending() { return pending; }

    boolean reserve(Object target, long now) {
        if (target != duel || pending || !active(now)) return false;
        pending = true;
        return true;
    }

    GuardResult finish(boolean landed) {
        if (!pending) return result;
        result = landed ? GuardResult.RIPOSTE : GuardResult.FAILURE;
        if (landed) spent = true;
        pending = false;
        return result;
    }

    GuardResult result() { return result; }
}
