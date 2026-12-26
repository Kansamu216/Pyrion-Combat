package dev.kansamu.pyrioncombat;

import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server thread only. Client requests contain six buttons, never a direction or a timestamp. */
@EventBusSubscriber(modid = PyrionCombat.ID)
final class CombatStep {
    static final int FORWARD=1, BACK=2, LEFT=4, RIGHT=8, UP=16, DOWN=32;
    // Leave a vulnerable gap between dodges. Every cooldown ends before stamina regenerates.
    static final int LAND=12, WATER=10, AIR=14, EVADE=5, INPUT_BUFFER=3;
    static final int BRAKE_END=9; // exclusive, before the earliest follow-up
    private static final Map<Player, State> players = new WeakHashMap<>();

    static boolean enabled(Player player, int flag) {
        var state = players.get(player);
        return state != null && state.has(flag);
    }

    static Stamina spendStamina(Player player, int cost) {
        var state = players.get(player);
        if (state == null || (!state.has(PyrionCombat.STEP) && !state.has(PyrionCombat.ATTACK)) || cost <= 0)
            return null;
        if (player.isCreative()) return state.stamina;
        long now = player.level().getGameTime();
        Stamina remaining = state.stamina.spend(cost, now);
        if (remaining == null) {
            if (now >= state.nextWarning) {
                state.nextWarning = now + 6;
                CombatNetwork.send(player, new CombatNetwork.Gauge(state.stamina, 0, true));
            }
            return null;
        }
        state.stamina = remaining;
        CombatNetwork.send(player, new CombatNetwork.Gauge(remaining, cost, false));
        return remaining;
    }

    private static final class State {
        int flags;
        Stamina stamina = Stamina.FULL;
        long nextWarning;
        long start = -EVADE, ready;
        int action;
        boolean usedAir, canBrake;
        int queuedKeys = -1;
        Counter counter;
        GuardOutcome guard = GuardOutcome.none();

        boolean has(int flag) { return (flags & PyrionCombat.allowed() & flag) != 0; }
    }

    static void configure(Player player, int flags) {
        var state = players.computeIfAbsent(player, ignored -> new State());
        state.flags = flags;
        // Toggling preferences must never refresh cooldowns or air charges.
        if (!state.has(PyrionCombat.COUNTER)) state.counter = null;
        if (!state.has(PyrionCombat.COUNTER)) state.guard = GuardOutcome.none();
        if (!state.has(PyrionCombat.ATTACK)) CombatAttack.disable(player);
        if (!state.has(PyrionCombat.STEP)) {
            state.start = -EVADE;
            state.canBrake = false;
            state.queuedKeys = -1;
        }
        if (state.has(PyrionCombat.STEP) || state.has(PyrionCombat.ATTACK))
            CombatNetwork.send(player, new CombatNetwork.Gauge(state.stamina, 0, false));
    }

    @SubscribeEvent
    static void logout(PlayerEvent.PlayerLoggedOutEvent event) { players.remove(event.getEntity()); }

    @SubscribeEvent
    static void changedLevel(PlayerEvent.PlayerChangedDimensionEvent event) { players.remove(event.getEntity()); }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide) return;
        var state = players.get(player);
        if (state == null) return;
        if (!player.isAlive()) {
            players.remove(player);
            return;
        }
        if (state.queuedKeys >= 0) {
            long now = player.level().getGameTime();
            if (!state.has(PyrionCombat.STEP) || !movementStateAllowed(player)
                    || CombatAttack.locked(player) || now > state.ready + INPUT_BUFFER) {
                state.queuedKeys = -1;
            } else if (now >= state.ready) {
                int keys = state.queuedKeys;
                state.queuedKeys = -1;
                attempt(player, keys);
            }
        }
        if (state.usedAir && (grounded(player) || player.isInWaterOrBubble())) state.usedAir = false;
        if (state.counter != null && !state.counter.active(player.level().getGameTime())) {
            if (state.guard.result() == GuardResult.SUCCESS) {
                state.guard = new GuardOutcome(GuardResult.FAILURE, 0, state.guard.multiplier(), false);
                guardFeedback(player, state.guard);
            }
            state.counter = null;
        }
    }

    private static boolean grounded(Player player) {
        return player.onGround() && !player.level().noCollision(player, player.getBoundingBox().move(0,-.08,0));
    }

    // Standing in shallow water still gives a firm footing. A submerged player
    // can dodge in three dimensions even while touching the pool floor.
    static int actionFor(Player player) {
        boolean supported = grounded(player);
        if (player.isInWaterOrBubble() && (!supported || player.isSwimming() || player.isUnderWater()
                || player.getFluidTypeHeight(NeoForgeMod.WATER_TYPE.value()) >= player.getBbHeight() * .5))
            return CombatNetwork.WATER_DODGE;
        return supported ? CombatNetwork.ROLL : CombatNetwork.AIR;
    }

    static Vec3 direction(int keys, float yaw, float pitch, boolean vertical) {
        int forward = axis(keys,FORWARD,BACK), left = axis(keys,LEFT,RIGHT);
        int rise = vertical ? axis(keys,UP,DOWN) : 0;
        if (forward==0 && left==0 && rise==0) forward=-1;
        // Explicit ascent and descent override the camera. Lateral steps are always level.
        float angle = vertical && rise==0 && forward>0 ? Math.clamp(pitch,-65f,65f) : 0;
        return Vec3.directionFromRotation(angle,yaw).scale(forward)
                .add(Vec3.directionFromRotation(0,yaw-90).scale(left)).add(0,rise,0).normalize();
    }

    private static int axis(int keys,int positive,int negative) {
        return ((keys & positive)!=0 ? 1 : 0) - ((keys & negative)!=0 ? 1 : 0);
    }


    static int stamina(Player player) {
        return players.get(player).stamina.available(player.level().getGameTime());
    }

    static boolean movementStateAllowed(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.getAbilities().flying
                && !player.isPassenger() && !player.isSleeping() && !player.isFallFlying()
                && !player.isAutoSpinAttack() && !player.onClimbable() && !player.isInLava()
                && (!player.isUsingItem() || player.getUseItem().getItem() instanceof ShieldItem);
    }

    static boolean attempt(Player player, int keys) {
        return attempt(player, keys, PyrionCombat.AIR_MODE.get());
    }

    static boolean attempt(Player player, int keys, PyrionCombat.AirMode mode) {
        var state = players.get(player);
        if (state == null || !state.has(PyrionCombat.STEP) || player.level().isClientSide
                || (keys & ~63) != 0 || !movementStateAllowed(player)) return false;
        long now = player.level().getGameTime();
        if (now < state.ready) {
            if (state.ready - now <= INPUT_BUFFER && state.queuedKeys < 0 && !CombatAttack.locked(player))
                state.queuedKeys = keys;
            return false;
        }
        if (CombatAttack.locked(player)) return false;
        int action = actionFor(player);
        boolean water = action == CombatNetwork.WATER_DODGE;
        boolean air = action == CombatNetwork.AIR;
        if (air && (state.usedAir || !state.has(PyrionCombat.AIR)
                || mode == PyrionCombat.AirMode.DISABLED || mode == PyrionCombat.AirMode.CHALLENGE
                && !PyrionCompat.inLandChallenge(player))) return false;
        var dir = direction(keys, player.getYRot(), player.getXRot(), water || air);
        if (!player.level().noCollision(player, player.getBoundingBox().move(dir.scale(.19)))) return false;
        state.queuedKeys = -1;
        int cost = Stamina.cost(action);
        Stamina remaining = spendStamina(player, cost);
        if (remaining == null) return false;
        int cooldown = water ? WATER : air ? AIR : LAND;
        var impulse = dir.scale(water ? .69 : air ? .72 : .95);
        if (!water && !air) impulse = impulse.add(0, Math.min(0, player.getDeltaMovement().y), 0);
        if (air) impulse = new Vec3(impulse.x, Math.clamp(impulse.y, -.64, .42), impulse.z);
        CombatAttack.dodge(player,water);
        state.action = action;
        state.start = now;
        state.ready = now + cooldown;
        state.usedAir = air;
        state.canBrake = water || air;
        player.setDeltaMovement(impulse);
        player.hurtMarked = true;
        if (player instanceof ServerPlayer server) {
            CombatNetwork.send(player, new CombatNetwork.Feedback(action, cooldown, (float)dir.x, (float)dir.z));
            var level = server.serverLevel();
            level.playSound(null, server.blockPosition(), water ? SoundEvents.PLAYER_SWIM : SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, .52f, water ? 1.48f : 1.24f);
            level.sendParticles(water ? ParticleTypes.BUBBLE : ParticleTypes.CLOUD,
                    player.getX(), player.getY()+.24, player.getZ(), 6, .19, .09, .19, .015);
        }
        return true;
    }

    // A short second tap cancels drift once. Keep gravity, fall distance and the original cooldown.
    static boolean brake(Player player) {
        var state = players.get(player);
        if (state == null || !state.canBrake || !state.has(PyrionCombat.STEP)
                || !movementStateAllowed(player)) return false;
        long elapsed = player.level().getGameTime() - state.start;
        if (elapsed < 2 || elapsed >= BRAKE_END || state.action != actionFor(player)) return false;
        boolean water = state.action == CombatNetwork.WATER_DODGE;
        if (!water && !state.usedAir) return false;
        var motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x * .15, water ? motion.y * .15 : motion.y, motion.z * .15);
        player.hurtMarked = true;
        state.canBrake = false;
        state.start = -EVADE;
        CombatAttack.cancel(player);
        return true;
    }

    static boolean evading(Player player) {
        var state = players.get(player);
        if (state == null || !state.has(PyrionCombat.STEP)) return false;
        long elapsed = player.level().getGameTime() - state.start;
        return elapsed >= 0 && elapsed < EVADE;
    }

    @SubscribeEvent
    static void mobMelee(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide
                || !evading(player) || !PyrionCombat.MOB_EVASION.get()) return;
        var source = event.getSource();
        if (source.is(DamageTypes.MOB_ATTACK) && !source.is(DamageTypeTags.BYPASSES_SHIELD)
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && source.getDirectEntity() instanceof Mob attacker && attacker instanceof Enemy
                && attacker == source.getEntity() && !PyrionCompat.ownsDamage(attacker))
            event.setCanceled(true);
    }

    static boolean guarded(Player player, Object duel) {
        var state = players.get(player);
        if (state == null || !state.has(PyrionCombat.COUNTER)) return false;
        int duration = Counter.duration(player.getCurrentItemAttackStrengthDelay());
        state.counter = new Counter(duel, player.level().getGameTime(), duration);
        state.guard = new GuardOutcome(GuardResult.SUCCESS, duration, 0, true);
        CombatNetwork.send(player, new CombatNetwork.Feedback(CombatNetwork.COUNTER, duration, 0, 0));
        guardFeedback(player, state.guard);
        return true;
    }

    static GuardOutcome guardOutcome(Player player) {
        var state = players.get(player);
        return state == null ? GuardOutcome.none() : state.guard;
    }

    static boolean guardWindow(Player player) {
        var state = players.get(player);
        return state != null && state.counter != null
                && state.counter.active(player.level().getGameTime());
    }

    static void melee(Player player, Object duel, BiPredicate<Float, Consumer<Boolean>> claim) {
        var state = players.get(player);
        if (state == null || !state.has(PyrionCombat.COUNTER)) return;
        if (CombatAttack.secondary(player)) return;
        var opportunity = state.counter;
        if (opportunity == null || !opportunity.reserve(duel, player.level().getGameTime())) {
            state.guard = new GuardOutcome(GuardResult.FAILURE, 0, 0, false);
            guardFeedback(player, state.guard);
            return;
        }
        float technique = CombatAttack.specialFactor(player);
        float factor = Math.max(1.35f, technique);
        boolean claimed = claim.test(factor, landed -> {
            var result = opportunity.finish(landed);
            state.guard = new GuardOutcome(result, opportunity.remaining(player.level().getGameTime()), factor, !landed);
            guardFeedback(player, state.guard);
            if (!landed || state.counter != opportunity) return;
            state.counter = null;
            CombatNetwork.send(player, new CombatNetwork.Feedback(CombatNetwork.COUNTER, 0, 0, 0));
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 1.15f, 1.45f);
        });
        if (claimed && opportunity.pending()) {
            opportunity.finish(false);
            state.guard = new GuardOutcome(GuardResult.FAILURE, opportunity.remaining(player.level().getGameTime()), factor, true);
            guardFeedback(player, state.guard);
        }
        if (claimed && technique != 1) CombatAttack.bossFactorApplied(player);
        if (!claimed && opportunity.pending()) {
            opportunity.finish(false);
            state.guard = new GuardOutcome(GuardResult.FAILURE, opportunity.remaining(player.level().getGameTime()), factor, true);
            guardFeedback(player, state.guard);
        }
    }

    private static void guardFeedback(Player player, GuardOutcome outcome) {
        CombatNetwork.send(player, new CombatNetwork.GuardFeedback(
                outcome.result().ordinal(), outcome.windowTicks(), outcome.multiplier(), outcome.riposteAvailable()));
    }
}
