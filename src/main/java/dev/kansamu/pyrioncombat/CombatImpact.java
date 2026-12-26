package dev.kansamu.pyrioncombat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Server-authoritative result consumed by effects, skills and encounter adapters. */
public interface CombatImpact {
    Player attacker();
    Entity target();
    AttackDescriptor attack();
    AttackDescriptor.Phase phase();
    boolean landed();
    float damage();
    String feedbackId();
}
