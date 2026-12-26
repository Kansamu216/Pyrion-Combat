package dev.kansamu.pyrioncombat;

import static dev.kansamu.pyrioncombat.AttackMove.*;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Only the logical server owns chains. Ordinary hits are observed, never replayed. */
@EventBusSubscriber(modid = PyrionCombat.ID)
final class CombatAttack {
    static final int BUFFER=3, WINDOW=8;
    private static final Map<Player, State> players = new WeakHashMap<>();

    private static final class State {
        int sequence;
        ItemStack held = ItemStack.EMPTY;
        AttackMove move = NONE;
        long ready, end, contact;
        long started;
        AttackDescriptor descriptor = AttackDescriptor.none();
        boolean queued, released;
        int pendingTarget = -1;
        long pendingTick;
        AttackMove pendingMove;
        // Valid only during the synchronous attack call.
        Entity striking;
        boolean secondary, claimed, landed;
        float damage;

        void start(Player p, AttackMove next, int recovery) {
            long now=p.level().getGameTime();
            held=p.getMainHandItem();
            move=next;
            started=now;
            descriptor=AttackDescriptor.from(next);
            ready=now+recovery;
            end=now+(next==DIVE || next==RAISE || next.cost>0 ? next.duration : recovery+WINDOW+1);
            contact=now+next.hit;
            queued=released=false;
            pendingTarget=-1;
            CombatNetwork.animate(p,next,recovery);
        }

        void clear(Player p) {
            if (move!=NONE && move.cost==0) CombatNetwork.animate(p,NONE,0);
            move=NONE;
            held=ItemStack.EMPTY;
            descriptor=AttackDescriptor.none();
            pendingTarget=-1;
            queued=released=false;
        }

        boolean valid(Player p) {
            return held==p.getMainHandItem() && weapon(held)==move.weapon
                    && (move!=DIVE && move!=CHASE || CombatStep.actionFor(p)==CombatNetwork.WATER_DODGE);
        }
    }

    private static boolean eligible(Player p) {
        return !p.level().isClientSide && CombatStep.enabled(p,PyrionCombat.ATTACK)
                && CombatStep.movementStateAllowed(p)
                && !p.isPassenger() && !p.isSleeping() && !p.isFallFlying() && !p.isAutoSpinAttack()
                && !p.isUsingItem() && weapon(p.getMainHandItem())!=null;
    }

    static boolean locked(Player p) {
        var s=players.get(p);
        return s!=null && s.move.cost>0 && p.level().getGameTime()<s.end;
    }

    static void disable(Player p) {
        var s=players.get(p);
        if (s!=null) s.clear(p);
    }

    static void cancel(Player p) {
        if (!locked(p)) disable(p);
    }

    static void dodge(Player p, boolean water) {
        cancel(p);
        if (water && eligible(p) && weapon(p.getMainHandItem())==Weapon.SPEAR)
            players.computeIfAbsent(p,ignored->new State()).start(p,DIVE,DIVE.hit);
    }

    // The client sends button transitions only. A queued press is settled in Post, after dodge requests.
    static void input(Player p, CombatNetwork.Input input) {
        if (p.level().isClientSide || !CombatStep.enabled(p,PyrionCombat.ATTACK)) return;
        var s=players.get(p);
        if (s==null || input.sequence()<=s.sequence || input.button()<CombatNetwork.Input.PRESS
                || input.button()>CombatNetwork.Input.CANCEL) return;
        s.sequence=input.sequence();
        if (locked(p)) return;
        if (input.button()==CombatNetwork.Input.CANCEL || !eligible(p) || !s.valid(p)) {
            s.clear(p);
            return;
        }
        if (input.button()==CombatNetwork.Input.RELEASE) {
            if (s.queued || s.move==RAISE) s.released=true;
            return;
        }
        long now=p.level().getGameTime();
        if (s.queued || s.move==RAISE || s.move.branch()==NONE || now>=s.end
                || now<s.ready-(s.move==DIVE ? 0 : BUFFER)) return;
        s.queued=true;
    }

    static AttackMove current(Player p) {
        var s=players.get(p);
        return s==null ? NONE : s.move;
    }

    static AttackDescriptor descriptor(Player p) {
        var s=players.get(p);
        return s==null ? AttackDescriptor.none() : s.descriptor;
    }

    static AttackDescriptor.Phase phase(Player p) {
        var s=players.get(p);
        return s==null ? AttackDescriptor.Phase.NONE
                : s.descriptor.phaseAt(p.level().getGameTime()-s.started);
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        var p=event.getEntity();
        if (p.level().isClientSide) return;
        var s=players.get(p);
        if (s==null) return;
        if (!p.isAlive()) {
            players.remove(p);
            return;
        }
        long now=p.level().getGameTime();
        if (s.pendingTarget!=-1 && now>s.pendingTick) s.clear(p);
        if (s.move==NONE) return;
        if (s.move.cost>0) {
            if (now>=s.end) {
                s.clear(p);
                return;
            }
            if (now>=s.contact && s.contact!=Long.MAX_VALUE) {
                s.contact=Long.MAX_VALUE;
                if (eligible(p) && s.valid(p) && charged(p)) {
                    for (var impact : AttackTargets.resolve(p,s.move)) {
                        CombatImpactAdapter.publish(impact);
                        CombatNetwork.impact(p,impact);
                    }
                }
                else p.resetAttackStrengthTicker();
            }
            return;
        }
        if (!eligible(p) || !s.valid(p) || (s.move!=RAISE && now>=s.end)) {
            s.clear(p);
            return;
        }
        if (s.move==RAISE) {
            if (now>=s.ready) commit(p,s,CHOP);
            else if (s.released) commit(p,s,SWEEP);
            return;
        }
        if (!s.queued || now<s.ready) return;
        if (!charged(p)) {
            if (s.move==DIVE || now>=s.ready+BUFFER) s.queued=false;
            return;
        }
        if (s.move.branch()==SWEEP && !s.released) s.start(p,RAISE,RAISE.hit);
        else commit(p,s,s.move.branch());
    }

    private static boolean charged(Player p) { return p.getAttackStrengthScale(.5f)>=1f; }

    private static void commit(Player p, State s, AttackMove move) {
        if (!charged(p) || CombatStep.spendStamina(p,move.cost)==null) {
            if (s.move==RAISE) s.clear(p);
            else s.queued=s.released=false;
            return;
        }
        s.start(p,move,0);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    static void attack(AttackEntityEvent event) {
        var p=event.getEntity();
        if (p.level().isClientSide || !CombatStep.enabled(p,PyrionCombat.ATTACK)) return;
        var s=players.get(p);
        if (s!=null && s.striking==AttackTargets.body(event.getTarget())) return;
        if (locked(p)) {
            event.setCanceled(true);
            return;
        }
        if (!eligible(p) || !charged(p) || !AttackTargets.valid(p,event.getTarget())) {
            cancel(p);
            return;
        }
        if (s==null) s=players.computeIfAbsent(p,ignored->new State());
        long now=p.level().getGameTime();
        AttackMove next=NONE;
        if (s.valid(p) && now>=s.ready && now<s.end) next=s.move.nextBasic();
        if (next==NONE) next=switch (weapon(p.getMainHandItem())) {
            case SWORD -> SLASH;
            case AXE -> HACK;
            case SPEAR -> JAB;
        };
        s.pendingTarget=AttackTargets.body(event.getTarget()).getId();
        s.pendingTick=now;
        s.pendingMove=next;
    }

    @SubscribeEvent
    static void damage(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide || event.getNewDamage()<=0) return;
        if (event.getEntity() instanceof Player hurt) cancel(hurt);
        var source=event.getSource();
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getDirectEntity() instanceof Player p)) return;
        var s=players.get(p);
        if (s==null) return;
        if (s.striking!=null) {
            if (s.striking==event.getEntity()) {
                s.landed=true;
                s.damage=event.getNewDamage();
            }
            return;
        }
        if (s.pendingTarget!=event.getEntity().getId() || s.pendingTick!=p.level().getGameTime()
                || s.pendingMove==null || !eligible(p)) return;
        s.start(p,s.pendingMove,Math.max(1,(int)Math.ceil(p.getCurrentItemAttackStrengthDelay()-.5f)));
    }

    @SubscribeEvent
    static void guard(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player p && !p.level().isClientSide) cancel(p);
    }

    @SubscribeEvent
    static void mine(PlayerInteractEvent.LeftClickBlock event) {
        if (!event.getEntity().level().isClientSide) cancel(event.getEntity());
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    static void sweep(SweepAttackEvent event) {
        if (!event.getEntity().level().isClientSide && locked(event.getEntity())) event.setSweeping(false);
    }

    static CombatImpact impact(Player p, Entity target, boolean secondary) {
        var s=players.get(p);
        if (s==null || s.striking!=null)
            return new AttackImpact(p,target,descriptor(p),AttackDescriptor.Phase.CONTACT,false,0);
        Entity body=target==null ? null : AttackTargets.body(target);
        s.striking=body;
        s.secondary=secondary;
        s.landed=s.claimed=false;
        s.damage=0;
        float before=body instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : 0;
        try {
            if (body==null) {
                // A miss is still a server-confirmed contact result.
            } else if (secondary) {
                // One attack spent the weapon wear and proc budget. The second body only receives damage.
                body.hurt(p.damageSources().playerAttack(p),
                        (float)p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)*.6f);
            } else p.attack(body);
            float after=body instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : before;
            boolean landed=s.landed || s.damage>0 || after<before;
            float damage=Math.max(s.damage,before-after);
            return new AttackImpact(p,body,s.descriptor,AttackDescriptor.Phase.CONTACT,landed,damage);
        } finally {
            s.striking=null;
            s.secondary=s.claimed=false;
        }
    }

    static boolean strike(Player p, Entity target, boolean secondary) {
        return impact(p,target,secondary).landed();
    }

    static boolean secondary(Player p) {
        var s=players.get(p);
        return s!=null && s.secondary;
    }

    static float specialFactor(Player p) {
        var s=players.get(p);
        return s!=null && s.striking!=null && !s.secondary ? s.move.power : 1;
    }

    static void bossFactorApplied(Player p) { players.get(p).claimed=true; }

    // Before armor, guard absorption and boss health gates. A claimed duet multiplier already ran.
    @SubscribeEvent(priority=EventPriority.HIGH)
    static void scale(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide || !event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || !(event.getSource().getDirectEntity() instanceof Player p)) return;
        var s=players.get(p);
        if (s!=null && !s.claimed && !s.secondary && s.striking==event.getEntity())
            event.setAmount(event.getAmount()*s.move.power);
    }

    @SubscribeEvent
    static void logout(PlayerEvent.PlayerLoggedOutEvent e) { players.remove(e.getEntity()); }

    @SubscribeEvent
    static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { players.remove(e.getEntity()); }
}
