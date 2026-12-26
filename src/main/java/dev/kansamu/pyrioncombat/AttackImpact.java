package dev.kansamu.pyrioncombat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

record AttackImpact(Player attacker, Entity target, AttackDescriptor attack,
        AttackDescriptor.Phase phase, boolean landed, float damage) implements CombatImpact {
    @Override
    public String feedbackId() { return attack.feedbackId(); }
}
