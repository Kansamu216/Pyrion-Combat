package dev.kansamu.pyrioncombat;

/** Snapshot exposed to optional encounter and client feedback adapters. */
public record GuardOutcome(GuardResult result, int windowTicks, float multiplier, boolean riposteAvailable) {
    static GuardOutcome none() { return new GuardOutcome(GuardResult.NONE, 0, 0, false); }
}
