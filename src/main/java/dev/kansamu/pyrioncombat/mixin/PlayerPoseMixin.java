package dev.kansamu.pyrioncombat.mixin;

import dev.kansamu.pyrioncombat.CombatPoses;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerPoseMixin {
    // The first overlay read follows HumanoidModel.setupAnim and Pyrion's optional equipment hook.
    // A mod replacing this whole method can suppress the pose without breaking gameplay.
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At(value = "FIELD", ordinal = 0,
                    target = "Lnet/minecraft/client/model/PlayerModel;leftPants:Lnet/minecraft/client/model/geom/ModelPart;"))
    private void pyrionCombat$pose(LivingEntity entity, float walk, float speed, float age,
                                   float yaw, float pitch, CallbackInfo ci) {
        CombatPoses.apply(entity, (PlayerModel<?>) (Object) this, age);
    }
}
