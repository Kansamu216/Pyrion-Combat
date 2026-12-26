package dev.kansamu.pyrioncombat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Called once per local model, after equipment posing and before the skin overlays are copied. */
public final class CombatPoses {
    private CombatPoses() {}

    public static void apply(LivingEntity entity, PlayerModel<?> model, float age) {
        if (age <= 0 || !(entity instanceof LocalPlayer player) || player != Minecraft.getInstance().player) return;
        CombatStepClient.pose(player, model, age);
        CombatAttackClient.pose(player, model, age);
        // Keep the shield impact as the final local overlay so a simultaneous
        // riposte animation cannot erase the guard hand recoil.
        CombatStepClient.guardOverlay(player, model, age);
    }
}
