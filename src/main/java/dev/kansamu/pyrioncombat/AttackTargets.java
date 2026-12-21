package dev.kansamu.pyrioncombat;

import static dev.kansamu.pyrioncombat.AttackMove.*;

import java.util.Comparator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

final class AttackTargets {
    private static final ResourceLocation MARLIN=ResourceLocation.fromNamespaceAndPath("pyrion","sunfin_marlin");

    static Entity body(Entity entity) { return entity instanceof PartEntity<?> part ? part.getParent() : entity; }

    static boolean valid(Player p, Entity target) {
        return target.isPickable() && target.isAttackable() && body(target) instanceof LivingEntity living
                && living.isAlive() && !(living instanceof Player) && !p.isAlliedTo(living) && p.canAttack(living);
    }

    private static Entity aimed(Player p, double range) {
        Vec3 eye=p.getEyePosition(), ray=p.getLookAngle().scale(range);
        var block=p.level().clip(new ClipContext(eye,eye.add(ray),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        Vec3 end=block.getLocation();
        var hit=ProjectileUtil.getEntityHitResult(p,eye,end,p.getBoundingBox().expandTowards(ray).inflate(1),
                target->valid(p,target),eye.distanceToSqr(end));
        return hit==null ? null : hit.getEntity();
    }

    private static boolean marlin(Entity e) {
        return MARLIN.equals(BuiltInRegistries.ENTITY_TYPE.getKey(body(e).getType()));
    }

    // Aiming establishes the primary. Only hostile secondary bodies within 45 degrees either side qualify.
    private static LivingEntity arc(Player p, double range, Entity first) {
        Vec3 eye=p.getEyePosition(), forward=Vec3.directionFromRotation(0,p.getYRot());
        return p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range),e->{
            if (!(e instanceof Enemy) || !valid(p,e) || first!=null && (body(first)==e || marlin(first) && marlin(e)))
                return false;
            var box=e.getBoundingBox();
            Vec3 dir=box.getCenter().subtract(eye).multiply(1,0,1).normalize();
            if (dir.dot(forward)<Math.sqrt(.5)-1e-6 || box.distanceToSqr(eye)>range*range
                    || box.minY>p.getBoundingBox().maxY || box.maxY<p.getY()) return false;
            return p.level().clip(new ClipContext(eye,box.getCenter(),ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
        }).stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    static void resolve(Player p, AttackMove move) {
        if (move==CHASE) shift(p,p.getLookAngle().scale(.8));
        double reach=p.entityInteractionRange();
        Entity first=aimed(p,reach);
        if (move==SWEEP && first==null) first=arc(p,reach,null);
        var extra=move==SWEEP && first!=null ? arc(p,reach,first) : null;
        p.swing(InteractionHand.MAIN_HAND,true);
        boolean landed=first!=null && CombatAttack.strike(p,first,false);
        p.resetAttackStrengthTicker();
        if (landed && extra!=null && valid(p,extra)) CombatAttack.strike(p,extra,true);
        if (landed && (move==RETREAT || move==RETURN)) {
            Vec3 direction=p.isInWaterOrBubble() ? p.getLookAngle() : Vec3.directionFromRotation(0,p.getYRot());
            shift(p,direction.scale(move==RETURN ? -1 : -.8));
        }
        if (move==SWEEP || !landed)
            p.level().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS,.55f,move==CHOP ? .76f : 1.15f);
    }

    // Use collision resolution before synchronising position. Keep the original fall distance and velocity.
    private static void shift(Player p, Vec3 distance) {
        var start=p.position();
        var velocity=p.getDeltaMovement();
        float fall=p.fallDistance;
        if (!p.level().noCollision(p,p.getBoundingBox().expandTowards(distance))) return;
        p.move(MoverType.SELF,distance);
        if (p instanceof ServerPlayer server && !server.isFakePlayer() && start.distanceToSqr(p.position())>1e-6)
            server.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());
        p.fallDistance=fall;
        p.setDeltaMovement(velocity);
    }
}
