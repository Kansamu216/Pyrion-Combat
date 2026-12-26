package dev.kansamu.pyrioncombat;

import static dev.kansamu.pyrioncombat.AttackMove.*;

import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;

final class AttackAnimation {
    // Wind, contact and residual follow-through weights. The loaded axe holds high into the chop.
    private record Phase(float wind, float hit, float trail) {
        float weight() { return wind+hit+trail; }
        static float ease(float f) {
            float x=Math.clamp(f,0,1);
            return x*x*(3-2*x);
        }
        static Phase at(AttackMove move,float age) {
            if (age<0 || age>=move.duration) return new Phase(0,0,0);
            if (move==RAISE) return new Phase(ease(age/6),0,0);
            float windEnd=move.hit*.42f;
            float follow=move.hit+(move.duration-move.hit)*.40f;
            float up=move==CHOP ? 1 : ease(age/windEnd);
            float strike=ease((age-windEnd)/(move.hit-windEnd));
            float pass=ease((age-move.hit)/(follow-move.hit));
            float down=ease((age-follow)/(move.duration-follow));
            return new Phase(up-strike,strike-pass,pass-down);
        }
    }

    private record Frame(float x,float y,float z,float pitch,float yaw,float roll,
                         float arm,float across,float twist,float lean) {}

    private static Frame sample(AttackMove action,Phase phase) {
        float w=phase.wind,h=phase.hit,t=phase.trail;
        return switch (action) {
            case SLASH,HACK,SWEEP -> {
                boolean sweep=action==SWEEP, axe=action==HACK;
                float width=sweep ? 1.34f : 1;
                yield new Frame(width*(.11f*w-.44f*h-.64f*t), (axe?.32f:.1f)*w+.14f*h-.12f*t,
                        .08f*w-.20f*h-.09f*t, (axe?22:10)*w-(axe?76:47)*h-68*t,
                        -17*w+29*h+48*t, (axe?15:44)*h+width*39*t-20*w,
                        (axe?-149:-99)*w-82*h-43*t, width*(39*w-14*h-45*t),
                        width*(20*w-16*h-32*t), -4*w+9*h+11*t);
            }
            case RISE,BACKSWING,RETREAT -> {
                float lift=action==RISE ? .34f : .11f;
                yield new Frame(-.66f*w-.46f*h+.03f*t,-.16f*w+.11f*h+lift*t,-.13f*w-.24f*h+.06f*t,
                        -74*w-49*h+5*t, 47*w+21*h-19*t, 60*w-13*h-39*t,
                        -46*w-86*h-(action==RISE ? 128 : 81)*t,-46*w+10*h+41*t,
                        -31*w+12*h+25*t,6*w+3*h-(action==RETREAT?14:6)*t);
            }
            case CUT,RAISE,CHOP -> {
                boolean axe=action!=CUT;
                yield new Frame(-.15f*w-.42f*h-.45f*t,(axe?.37f:.26f)*w+.10f*h-.21f*t,
                        .09f*w-.28f*h-.12f*t,24*w-80*h-106*t,13*w+22*h+26*t,-15*w+8*h+11*t,
                        -155*w-74*h-33*t,13*w-15*h-19*t,13*w-12*h-22*t,-9*w+14*h+17*t);
            }
            case JAB,LUNGE,THRUST,RETURN,CHASE -> {
                float thrust=switch(action) {
                    case JAB -> .29f;
                    case CHASE -> .52f;
                    case THRUST -> .46f;
                    default -> .40f;
                };
                yield new Frame(-.09f*w-.38f*h-.22f*t, .04f*w+.17f*h+.09f*t,
                        .15f*w-thrust*h+(action==RETURN?.14f:-.08f)*t,
                        -48*w-102*h-84*t, 8*w+16*h+11*t, -7*w-3*h,
                        -42*w-97*h-69*t, 17*w-9*h-4*t,19*w-32*h-13*t,
                        -4*w+(action==CHASE?21:10)*h+(action==RETURN?-11:4)*t);
            }
            default -> throw new IllegalArgumentException(action.name());
        };
    }

    static void hand(LocalPlayer player, RenderHandEvent event, AttackMove action, float age, float impactRecoil) {
        var phase=Phase.at(action,age);
        if (phase.weight()<=0) return;
        var f=sample(action,phase);
        boolean left=player.getMainArm()==HumanoidArm.LEFT;
        int sign=left ? -1 : 1;
        var pose=event.getPoseStack();
        pose.pushPose();
        try {
            pose.translate(sign*(.56f+f.x),-.52f+f.y-.6f*event.getEquipProgress()*(1-phase.weight()),-.72f+f.z);
            pose.mulPose(Axis.YP.rotationDegrees(sign*f.yaw));
            pose.mulPose(Axis.ZP.rotationDegrees(sign*f.roll));
            pose.mulPose(Axis.XP.rotationDegrees(f.pitch));
            pose.translate(0,impactRecoil*.04f,-impactRecoil*.18f);
            pose.mulPose(Axis.XP.rotation(impactRecoil));
            Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(
                    player,event.getItemStack(),left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                            : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,left,pose,event.getMultiBufferSource(),
                    event.getPackedLight());
            event.setCanceled(true);
        } finally {
            pose.popPose();
        }
    }

    static void impactModel(LocalPlayer player, PlayerModel<?> m, boolean landed, float age) {
        float recoil = ImpactFeedbackVisuals.modelRecoil(landed, age);
        if (recoil == 0) return;
        int side = player.getMainArm()==HumanoidArm.RIGHT ? 1 : -1;
        var arm = side==1 ? m.rightArm : m.leftArm;
        m.body.xRot += recoil*.35f;
        arm.xRot -= recoil*(1.0f+.25f*m.swimAmount);
        arm.zRot += side*recoil*.35f;
    }

    static void model(LocalPlayer player, PlayerModel<?> m, AttackMove action, float age) {
        var phase=Phase.at(action,age);
        if (phase.weight()<=0) return;
        var f=sample(action,phase);
        float r=Mth.DEG_TO_RAD, keep=1-phase.weight();
        int side=player.getMainArm()==HumanoidArm.RIGHT ? 1 : -1;
        var arm=side==1 ? m.rightArm : m.leftArm;
        var free=side==1 ? m.leftArm : m.rightArm;
        float twist=m.body.yRot*keep+side*f.twist*r;
        m.body.yRot=twist;
        m.body.xRot+=f.lean*r*(1-.65f*m.swimAmount);
        m.rightArm.x=-5*Mth.cos(twist);
        m.rightArm.z=5*Mth.sin(twist);
        m.leftArm.x=-m.rightArm.x;
        m.leftArm.z=-m.rightArm.z;
        arm.xRot=arm.xRot*keep+f.arm*r+(.9f*phase.hit+.44f*phase.trail)
                *Mth.lerp(m.swimAmount,m.head.xRot,-Mth.HALF_PI);
        arm.yRot=arm.yRot*keep+side*r*f.across;
        arm.zRot=arm.zRot*keep+side*r*(9*phase.wind+5*phase.hit-5*phase.trail);
        if (player.getOffhandItem().isEmpty()) {
            free.xRot=free.xRot*keep-(action.weapon==Weapon.AXE ? 1.22f : .61f)*phase.wind-.62f*phase.hit;
            free.yRot-=side*.4f*phase.hit;
        }
        if (m.swimAmount==0 && player.onGround()) {
            float step=side*(.17f*phase.hit+.08f*phase.trail-.07f*phase.wind);
            m.rightLeg.xRot+=step;
            m.leftLeg.xRot-=step;
        }
    }

    // Only the local player receives full skeletal animation. Peers see a brief directional trace.
    static void trace(Player player, AttackMove action) {
        var eye=player.getEyePosition();
        Vec3 aim=player.getLookAngle();
        var side=Vec3.directionFromRotation(0,player.getYRot()-90);
        for (int i=-3;i<=3;i++) {
            float u=i/3f;
            var loc=eye.add(aim.scale(1.2)).add(0,-.36,0);
            loc=switch (action) {
                case SWEEP,RETREAT -> loc.add(side.scale(u)).subtract(aim.scale(u*u*.38));
                case CHOP -> loc.add(0,.78*u,0);
                default -> loc.add(aim.scale(.8*u));
            };
            player.level().addParticle(action==CHASE ? ParticleTypes.BUBBLE : ParticleTypes.CRIT,
                    loc.x,loc.y,loc.z,aim.x*.04,aim.y*.04,aim.z*.04);
        }
    }
}
