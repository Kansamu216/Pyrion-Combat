package dev.kansamu.pyrioncombat;

import static dev.kansamu.pyrioncombat.AttackMove.*;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.model.PlayerModel;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=PyrionCombat.ID,value=Dist.CLIENT)
final class CombatAttackClient {
    private static final KeyMapping KEY=new KeyMapping("key.pyrion_combat.technique",
            InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_G,"key.categories.gameplay");
    private static LocalPlayer owner;
    private static int sequence, start, recovery, resetAt=-1;
    private static boolean pressed;
    private static AttackMove move=NONE;
    private static ItemStack held=ItemStack.EMPTY;
    private static CombatNetwork.ImpactFeedback impactFeedback;
    private static int impactStart=-1;
    private static int impactActor=-1;
    private static boolean impactLanded;

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) { event.register(KEY); }

    private static void track(LocalPlayer player) {
        if (owner==player) return;
        owner=player;
        resetAt=-1;
        move=NONE;
        held=ItemStack.EMPTY;
        pressed=false;
        impactFeedback=null;
        impactStart=-1;
        impactActor=-1;
        impactLanded=false;
    }

    static void receive(CombatNetwork.Motion packet) {
        var mc=Minecraft.getInstance();
        track(mc.player);
        if (owner==null || packet.move()<0 || packet.move()>=AttackMove.values().length) return;
        var action=AttackMove.values()[packet.move()];
        if (packet.actor()!=owner.getId()) {
            if (PyrionCombat.ATTACK_POSE.get() && action.cost>0
                    && owner.level().getEntity(packet.actor()) instanceof Player other && !other.isInvisibleTo(owner))
                AttackAnimation.trace(other,action);
            return;
        }
        move=action;
        held=owner.getMainHandItem();
        int delay=(int)Math.clamp(owner.level().getGameTime()-packet.start(),0L,Math.max(0,action.hit-1L));
        start=owner.tickCount-delay;
        recovery=packet.recovery();
        if (action.cost>0) resetAt=start+action.hit;
    }

    static void receive(CombatNetwork.ImpactFeedback packet) {
        var mc=Minecraft.getInstance();
        track(mc.player);
        if (owner==null) return;
        impactFeedback=packet;
        impactStart=owner.tickCount;
        impactActor=packet.actor();
        impactLanded=packet.landed();
        var target=packet.target()<0 ? null : owner.level().getEntity(packet.target());
        double x=target==null ? owner.getX() : target.getX();
        double y=target==null ? owner.getEyeY()-.25 : target.getY()+target.getBbHeight()*.5;
        double z=target==null ? owner.getZ() : target.getZ();
        if (ImpactFeedbackVisuals.clientSoundAllowed(packet.landed(),packet.feedbackId()))
            owner.level().playLocalSound(x,y,z,SoundEvents.PLAYER_ATTACK_STRONG,
                    SoundSource.PLAYERS,ImpactFeedbackVisuals.soundVolume(true),
                    ImpactFeedbackVisuals.soundPitch(true),false);
        var particle=packet.landed() ? ParticleTypes.CRIT : ParticleTypes.POOF;
        int count=ImpactFeedbackVisuals.particleCount(packet.landed());
        for (int i=0;i<count;i++) {
            double spread=(i-(count-1)*.5)*.08;
            owner.level().addParticle(particle,x+spread,y+spread*.35,z-spread,
                    packet.landed() ? spread*.4 : 0, packet.landed() ? .08 : .025, packet.landed() ? -spread*.4 : 0);
        }
    }

    private static void send(int button) {
        var connection=Minecraft.getInstance().getConnection();
        if (connection!=null && CombatStepClient.active(PyrionCombat.ATTACK)
                && connection.hasChannel(CombatNetwork.Input.TYPE))
            connection.send(new CombatNetwork.Input(++sequence,button));
    }

    private static void cancel() {
        if (pressed || (move!=NONE && move.cost==0)) send(CombatNetwork.Input.CANCEL);
        pressed=false;
        move=NONE;
    }

    @SubscribeEvent
    static void miss(PlayerInteractEvent.LeftClickEmpty event) {
        if (owner!=null && event.getEntity()==owner && move.cost==0) cancel();
    }

    @SubscribeEvent
    static void input(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        track(mc.player);
        if (owner!=null && resetAt>=0 && owner.tickCount>=resetAt) {
            owner.resetAttackStrengthTicker();
            resetAt=-1;
        }
        boolean tap=false;
        while (KEY.consumeClick()) tap=true;
        if (owner==null || !CombatStepClient.active(PyrionCombat.ATTACK) || !CombatNetwork.supports(mc.getConnection())) {
            pressed=false;
            move=NONE;
            return;
        }
        if (!CombatStepClient.movementInputAllowed(owner) || owner.isUsingItem()
                || mc.screen!=null || mc.getOverlay()!=null || mc.isPaused()
                || weapon(owner.getMainHandItem())==null || mc.gameMode==null || mc.gameMode.isDestroying()) {
            cancel();
            return;
        }
        if (move!=NONE && held.getItem()!=owner.getMainHandItem().getItem()) cancel();
        if (move!=NONE && owner.tickCount-start>=(move.cost>0 || move==DIVE ? move.duration
                : recovery+CombatAttack.WINDOW+1)) move=NONE;
        if (tap && !pressed) {
            send(CombatNetwork.Input.PRESS);
            pressed=true;
        }
        if (pressed && !KEY.isDown()) {
            send(CombatNetwork.Input.RELEASE);
            pressed=false;
        }
    }

    private static boolean visible() {
        return owner!=null && owner.isAlive() && !owner.isUsingItem() && !owner.isPassenger()
                && !owner.isSleeping() && !owner.isFallFlying() && move!=NONE && move!=DIVE
                && move.weapon==weapon(owner.getMainHandItem()) && CombatStepClient.active(PyrionCombat.ATTACK);
    }

    static void pose(LocalPlayer player, PlayerModel<?> model, float age) {
        if (player==owner && visible() && PyrionCombat.ATTACK_POSE.get())
            if (!CombatStepClient.dodgePoseActive(player,age))
                AttackAnimation.model(player,model,move,age-start);
        if (player==owner && impactActor==owner.getId()
                && ImpactFeedbackVisuals.thirdPersonImpactAllowed(PyrionCombat.ATTACK_POSE.get(),
                        CombatStepClient.dodgePoseActive(player,age)))
            AttackAnimation.impactModel(player,model,impactLanded,owner.tickCount-impactStart);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    static void hand(RenderHandEvent event) {
        if (event.getHand()!=InteractionHand.MAIN_HAND
                || !ImpactFeedbackVisuals.firstPersonAttackAllowed(visible(),PyrionCombat.FIRST_PERSON.get(),
                        weapon(event.getItemStack())==move.weapon,PyrionCompat.isTimingShield(event.getItemStack()))) return;
        float age=owner.tickCount-start+event.getPartialTick();
        float impactAge=owner.tickCount-impactStart+event.getPartialTick();
        if (CombatStepClient.dodgePoseActive(owner,owner.tickCount+event.getPartialTick())) return;
        AttackAnimation.hand(owner,event,move,age,
                impactActor==owner.getId() ? ImpactFeedbackVisuals.handRecoil(impactLanded,impactAge) : 0);
    }

    private static Component name(AttackMove next) {
        return Component.translatable("move.pyrion_combat."+next.name().toLowerCase(Locale.ROOT))
                .append(" "+next.cost);
    }

    @SubscribeEvent
    static void hud(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (owner==null || mc.player!=owner || mc.getCameraEntity()!=owner || mc.options.hideGui || mc.screen!=null || !PyrionCombat.HUD.get()
                || !CombatStepClient.active(PyrionCombat.ATTACK) || move.branch()==NONE
                || weapon(owner.getMainHandItem())!=move.weapon || owner.isUsingItem()) return;
        int age=owner.tickCount-start;
        if ((move==DIVE && (age<DIVE.hit || age>=DIVE.duration || owner.getAttackStrengthScale(.5f)<1
                || CombatStep.actionFor(owner)!=CombatNetwork.WATER_DODGE))
                || move!=RAISE && age<recovery-CombatAttack.BUFFER) return;
        var next=move.branch();
        var label=Component.empty().append(KEY.getTranslatedKeyMessage()).append("  ").append(name(next));
        if (next==SWEEP) label.append(" / ").append(name(CHOP));
        int left=CombatStepClient.points()-next.cost;
        int color=left<0 ? 0xffff8866 : age<recovery && move!=RAISE ? 0xffabb8c5 : 0xffd3ffe0;
        var g=event.getGuiGraphics();
        int x=g.guiWidth()/2, y=g.guiHeight()/2+25;
        int width=mc.font.width(label);
        g.drawString(mc.font,label,x-width/2,y,color,true);
        if (left>=0 && CombatStepClient.active(PyrionCombat.STEP) && left<Stamina.cost(CombatStep.actionFor(owner))) {
            int leaf=x+width/2+4;
            g.fill(leaf,y+4,leaf+1,y+7,0xffffc15c);
            g.fill(leaf+1,y+3,leaf+4,y+4,0xffffc15c);
            g.fill(leaf+4,y+2,leaf+5,y+6,0xffffc15c);
            g.fill(leaf+1,y+6,leaf+4,y+7,0xffffc15c);
        }
        if (move==RAISE) {
            g.fill(x-16,y+10,x+16,y+12,0x990f1722);
            g.fill(x-16,y+10,x-16+4*Math.clamp(age,0,8),y+12,0xffffc15c);
        }
    }
}
