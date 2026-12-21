package dev.kansamu.pyrioncombat;

/** A shared clock for movement and weapon techniques. Only a successful action replaces the snapshot. */
record Stamina(int points, long resumeAt) {
    static final int MAX = 100, DELAY = 20;
    static final Stamina FULL = new Stamina(MAX, 0);

    static int cost(int action) {
        return switch (action) {
            case CombatNetwork.ROLL, CombatNetwork.WATER_DODGE -> 30;
            case CombatNetwork.AIR -> 40;
            default -> throw new IllegalArgumentException("Unknown movement action " + action);
        };
    }

    int available(long now) {
        return points + Math.clamp(now - resumeAt, 0, MAX - points);
    }

    Stamina spend(int cost, long now) {
        int remaining = available(now) - cost;
        return remaining < 0 ? null : new Stamina(remaining, now + DELAY);
    }
}
