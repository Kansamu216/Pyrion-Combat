package dev.kansamu.pyrioncombat;

/** Server-owned description of one attack's timing and presentation contract. */
public record AttackDescriptor(String id, int cost, int contactTick, int duration,
        float power, String feedbackId) {
    public enum Phase { NONE, WINDUP, CONTACT, RECOVERY }

    static AttackDescriptor none() {
        return new AttackDescriptor("none", 0, 0, 0, 0, "pyrion_combat:none");
    }

    static AttackDescriptor from(AttackMove move) {
        if (move == AttackMove.NONE) return none();
        String id = move.name().toLowerCase(java.util.Locale.ROOT);
        return new AttackDescriptor(id, move.cost, move.hit, move.duration, move.power,
                "pyrion_combat:" + id + "_contact");
    }

    public int windupTicks() { return contactTick; }

    public int recoveryTicks() { return Math.max(0, duration - contactTick - 1); }

    public boolean activeAt(long age) { return age >= 0 && age < duration; }

    public Phase phaseAt(long age) {
        if (!activeAt(age)) return Phase.NONE;
        if (age < contactTick) return Phase.WINDUP;
        if (age == contactTick) return Phase.CONTACT;
        return Phase.RECOVERY;
    }
}
