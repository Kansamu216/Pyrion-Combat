package dev.kansamu.pyrioncombat;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Quaternionf;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=PyrionCombat.ID,value=Dist.CLIENT)
final class CombatStepClient {
    private static final KeyMapping STEP=new KeyMapping("key.pyrion_combat.evade",InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,"key.categories.movement");
    private static LocalPlayer owner;
    private static int requested = -1, enabled, rollStart = -10, brakeEnd;
    private static float motionX, motionZ;
    private static int waterStart = -10;
    private static int ready, duration, counterEnd, counterDuration;
    private static int lastStepInput = -1;
    private static CombatNetwork.Gauge gauge;
    private static int gaugeTick, cost;
    private static CombatNetwork.GuardFeedback guardFeedback;
    private static GuardResult guardResult = GuardResult.NONE;
    private static int guardStart = -100;
    private static InteractionHand guardHand = InteractionHand.MAIN_HAND;

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) { event.register(STEP); }

    static int points() {
        return owner != null && owner.isCreative() ? Stamina.MAX
                : gauge == null || owner == null ? Stamina.MAX : gauge.stamina().available(owner.level().getGameTime());
    }

    static boolean active(int flag) { return (enabled & flag) != 0; }

    static boolean movementInputAllowed(LocalPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.getAbilities().flying
                && !player.isPassenger() && !player.isSleeping() && !player.isFallFlying()
                && !player.isAutoSpinAttack() && !player.onClimbable() && !player.isInLava()
                && (!player.isUsingItem() || player.getUseItem().getItem() instanceof ShieldItem);
    }

    private static void track(LocalPlayer player) {
        if (owner==player) return;
        owner=player;
        gauge = null;
        guardFeedback = null;
        guardResult = GuardResult.NONE;
        guardStart = -100;
        guardHand = InteractionHand.MAIN_HAND;
        requested = -1;
        enabled = 0;
        lastStepInput = -1;
        waterStart = rollStart = -10;
        brakeEnd=ready=duration=counterEnd=counterDuration=0;
    }

    static void receive(CombatNetwork.Gauge snapshot) {
        track(Minecraft.getInstance().player);
        if (owner == null) return;
        gauge = snapshot;
        gaugeTick = owner.tickCount;
        cost = Stamina.cost(CombatStep.actionFor(owner));
    }

    static void receive(CombatNetwork.Feedback feedback) {
        track(Minecraft.getInstance().player);
        if (owner == null) return;
        int value = feedback.value();
        switch (feedback.action()) {
            case CombatNetwork.OPTIONS -> enabled = requested & value;
            case CombatNetwork.COUNTER -> counterEnd = owner.tickCount + (counterDuration = value);
            case CombatNetwork.ROLL, CombatNetwork.WATER_DODGE, CombatNetwork.AIR -> {
                // Count the trip to the server within the local input window. Starting at
                // receipt could turn a second dodge at tick 10 into a late brake request.
                int inputTick = lastStepInput < 0 ? owner.tickCount : lastStepInput;
                lastStepInput = -1;
                ready = inputTick + (duration = value);
                brakeEnd = feedback.action() == CombatNetwork.ROLL ? 0 : inputTick + CombatStep.BRAKE_END;
                rollStart = feedback.action() == CombatNetwork.ROLL ? owner.tickCount : -10;
                waterStart = feedback.action() == CombatNetwork.WATER_DODGE ? owner.tickCount : -10;
                motionX = feedback.x();
                motionZ = feedback.z();
            }
        }
    }

    static void receive(CombatNetwork.GuardFeedback feedback) {
        track(Minecraft.getInstance().player);
        if (owner == null) return;
        guardFeedback = feedback;
        guardResult = feedback.result() >= 0 && feedback.result() < GuardResult.values().length
                ? GuardResult.values()[feedback.result()] : GuardResult.NONE;
        guardStart = owner.tickCount;
        guardHand = shieldHand(owner);
        playGuardSound(guardResult);
    }

    private static InteractionHand shieldHand(LocalPlayer player) {
        if (player.isUsingItem() && PyrionCompat.isTimingShield(player.getUseItem()))
            return player.getUsedItemHand();
        if (PyrionCompat.isTimingShield(player.getMainHandItem())) return InteractionHand.MAIN_HAND;
        if (PyrionCompat.isTimingShield(player.getOffhandItem())) return InteractionHand.OFF_HAND;
        return InteractionHand.MAIN_HAND;
    }

    private static void playGuardSound(GuardResult result) {
        if (result == GuardResult.NONE) return;
        var sound = switch (result) {
            case SUCCESS -> SoundEvents.SHIELD_BLOCK;
            case RIPOSTE -> SoundEvents.PLAYER_ATTACK_CRIT;
            case FAILURE -> SoundEvents.SHIELD_BREAK;
            default -> null;
        };
        if (sound == null || owner.level() == null) return;
        float volume = result == GuardResult.FAILURE ? .45f : .8f;
        float pitch = switch (result) {
            case SUCCESS -> 1.18f;
            case RIPOSTE -> 1.35f;
            default -> .72f;
        };
        owner.level().playLocalSound(owner, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static float guardAge(float partialTick) {
        return owner == null ? -1 : owner.tickCount + partialTick - guardStart;
    }

    private static boolean canAnimate() {
        var mc = Minecraft.getInstance();
        return owner != null && mc.screen == null && !mc.options.getCameraType().isFirstPerson()
                && (enabled & PyrionCombat.STEP) != 0 && owner.isAlive() && !owner.isPassenger()
                && !owner.isFallFlying() && !owner.isSleeping();
    }

    private static float rollProgress(float age) {
        if (!canAnimate() || !PyrionCombat.ROLL.get()) return 0;
        float u = (age - rollStart) / 9f;
        return u > 0 && u < 1 ? u : 0;
    }

    static boolean dodgePoseActive(LocalPlayer player, float age) {
        if (player != owner || !canAnimate()) return false;
        float waterAge = age - waterStart;
        return waterAge >= 0 && waterAge < 8 && PyrionCombat.WATER_POSE.get()
                || rollProgress(age) > 0;
    }

    static void pose(LocalPlayer player, PlayerModel<?> model, float age) {
        if (player != owner) return;
        if (!canAnimate()) return;
        float waterAge = age - waterStart;
        if (waterAge >= 0 && waterAge < 8 && PyrionCombat.WATER_POSE.get()) {
            waterDodge(model, waterAge);
            return;
        }
        float u = rollProgress(age);
        if (u == 0) return;
        float curl = Mth.sin(u * Mth.PI);
        curl *= 2 - curl;
        model.head.xRot = Mth.lerp(curl, model.head.xRot, .78f);
        model.hat.copyFrom(model.head);
        model.body.xRot = Mth.lerp(curl, model.body.xRot, .36f);
        model.rightLeg.xRot = Mth.lerp(curl, model.rightLeg.xRot, -1.55f);
        model.leftLeg.xRot = Mth.lerp(curl, model.leftLeg.xRot, -1.21f);
        model.rightArm.xRot = Mth.lerp(curl, model.rightArm.xRot, -1.72f);
        model.leftArm.xRot = Mth.lerp(curl, model.leftArm.xRot, -1.96f);
    }

    static void guardOverlay(LocalPlayer player, PlayerModel<?> model, float age) {
        if (player != owner) return;
        if (!PyrionCombat.PARRY.get() || !active(PyrionCombat.COUNTER)) return;
        float weight = GuardFeedbackVisuals.guardArmWeight(guardResult, age - guardStart);
        if (weight == 0) return;
        boolean left = guardHand == InteractionHand.OFF_HAND
                ? player.getMainArm() == HumanoidArm.RIGHT : player.getMainArm() == HumanoidArm.LEFT;
        var shield = left ? model.leftArm : model.rightArm;
        var free = left ? model.rightArm : model.leftArm;
        float sign = left ? -1 : 1;
        shield.xRot -= sign * .48f * weight;
        shield.yRot += sign * .20f * weight;
        shield.zRot -= sign * .30f * weight;
        model.body.xRot -= .08f * weight;
        free.xRot += .12f * weight;
    }

    @SubscribeEvent
    static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (owner == null || event.getCamera().getEntity() != owner || !PyrionCombat.PARRY.get()
                || !active(PyrionCombat.COUNTER)) return;
        float age = guardAge((float) event.getPartialTick());
        event.setRoll(event.getRoll() + GuardFeedbackVisuals.cameraRoll(guardResult, age));
        event.setPitch(event.getPitch() + GuardFeedbackVisuals.cameraPitch(guardResult, age));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void guardHand(RenderHandEvent event) {
        if (owner == null || event.getHand() != guardHand || !PyrionCombat.PARRY.get()
                || !active(PyrionCombat.COUNTER)) return;
        float age = guardAge(event.getPartialTick());
        if (!GuardFeedbackVisuals.firstPersonRenderable(guardResult, age, event.getHand() == guardHand,
                PyrionCompat.isTimingShield(event.getItemStack()))) return;
        float weight = GuardFeedbackVisuals.guardArmWeight(guardResult, age);
        boolean left = event.getHand() == InteractionHand.OFF_HAND
                ? owner.getMainArm() == HumanoidArm.RIGHT : owner.getMainArm() == HumanoidArm.LEFT;
        var pose = event.getPoseStack();
        pose.pushPose();
        try {
            float sign = left ? -1 : 1;
            pose.translate(sign * .06f * weight, -.02f * weight, -.08f * weight);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(sign * 8f * weight));
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-sign * 10f * weight));
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-7f * weight));
            Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(
                    owner, event.getItemStack(), left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                            : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, left, pose, event.getMultiBufferSource(),
                    event.getPackedLight());
            event.setCanceled(true);
        } finally {
            pose.popPose();
        }
    }

    // One push, glide and recovery over the current swimming pose. Keep the
    // player's head, held shield, attack arm and camera under normal control.
    private static void waterDodge(PlayerModel<?> model, float age) {
        float yaw = owner.yBodyRot * Mth.DEG_TO_RAD;
        float side = motionX * Mth.cos(yaw) + motionZ * Mth.sin(yaw);
        float push = Mth.sin(Math.min(1f, age / 4f) * Mth.PI);
        float glide = Mth.sin(age / 8f * Mth.PI);
        float kick = .55f * push - .20f * glide;
        model.body.yRot += side * .30f * glide;
        model.leftLeg.xRot += kick;
        model.rightLeg.xRot -= kick;
        if (owner.isUsingItem() || owner.swinging) return;
        model.leftArm.zRot -= (.40f - side * .22f) * glide;
        model.rightArm.zRot += (.40f + side * .22f) * glide;
        model.leftArm.xRot += .35f * push;
        model.rightArm.xRot += .35f * push;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void beforeRoll(RenderPlayerEvent.Pre event) { rotate(event, false); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void afterRoll(RenderPlayerEvent.Post event) { rotate(event, true); }

    // Undo the local player's transform before vanilla renders fire, shadows and debug boxes.
    private static void rotate(RenderPlayerEvent event, boolean inverse) {
        if (owner == null || event.getEntity() != owner) return;
        float u = rollProgress(owner.tickCount + event.getPartialTick());
        if (u == 0) return;
        float phase = u * u * (3 - 2 * u);
        float angle = 2 * Mth.PI * phase;
        float pivot = owner.getBbHeight() * .5f;
        float lift = pivot - .24f * Math.abs(Mth.sin(angle));
        var pose = event.getPoseStack();
        pose.translate(0, inverse ? pivot : lift, 0);
        pose.mulPose(new Quaternionf().rotationAxis(inverse ? -angle : angle, motionZ, 0, -motionX));
        pose.translate(0, inverse ? -lift : -pivot, 0);
    }

    @SubscribeEvent
    static void input(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        track(mc.player);
        boolean press=false;
        while (STEP.consumeClick()) press=true;
        var connection = mc.getConnection();
        if (owner == null || !CombatNetwork.supports(connection)) {
            requested = -1;
            gauge = null;
            enabled = 0;
            return;
        }
        // Cancel the old animation on crossing the surface. It cannot restart on re-entry.
        if (owner.tickCount - rollStart < 9 && CombatStep.actionFor(owner) == CombatNetwork.WATER_DODGE)
            rollStart = -10;
        if (owner.tickCount - waterStart < 8 && CombatStep.actionFor(owner) != CombatNetwork.WATER_DODGE)
            waterStart = -10;
        int flags = CombatNetwork.negotiated(PyrionCombat.preferences(),connection::hasChannel);
        if (flags != requested) {
            requested = flags;
            gauge = null;
            enabled = 0;
            lastStepInput = -1;
            ready = counterEnd = brakeEnd = 0;
            connection.send(new CombatNetwork.Preferences(flags));
        }
        if (gauge != null && PyrionCombat.STAMINA_HUD.get() && !mc.isPaused())
            cost = Stamina.cost(CombatStep.actionFor(owner));
        if (!press || (enabled & PyrionCombat.STEP) == 0 || !movementInputAllowed(owner)
                || mc.screen != null || mc.getOverlay() != null || mc.isPaused()) return;
        if (owner.tickCount < brakeEnd) {
            connection.send(new CombatNetwork.Request(CombatNetwork.Request.BRAKE));
            return;
        }
        var k=mc.options;
        int keys=(k.keyUp.isDown()?CombatStep.FORWARD:0) | (k.keyDown.isDown()?CombatStep.BACK:0)
                | (k.keyLeft.isDown()?CombatStep.LEFT:0) | (k.keyRight.isDown()?CombatStep.RIGHT:0)
                | (k.keyJump.isDown()?CombatStep.UP:0) | (k.keyShift.isDown()?CombatStep.DOWN:0);
        // A request inside the server cooldown window may be buffered there.
        // Let the confirmation tick anchor that queued action instead of the
        // earlier key press, otherwise the local cooldown ends too soon.
        lastStepInput = owner.tickCount < ready ? -1 : owner.tickCount;
        connection.send(new CombatNetwork.Request(keys));
    }

    @SubscribeEvent
    static void registerStamina(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.ARMOR_LEVEL,
                ResourceLocation.fromNamespaceAndPath(PyrionCombat.ID, "stamina"),
                (graphics, delta) -> drawStamina(graphics));
    }

    @SuppressWarnings("deprecation") // Batch the small pixel quads into one flush on 1.21.1.
    private static void drawStamina(GuiGraphics graphics) {
        var mc = Minecraft.getInstance();
        if (gauge == null || (enabled & (PyrionCombat.STEP | PyrionCombat.ATTACK)) == 0 || !PyrionCombat.STAMINA_HUD.get()
                || owner == null || mc.player != owner || mc.getCameraEntity() != owner || mc.options.hideGui
                || !owner.isAlive() || owner.isSpectator() || owner.isCreative() || mc.gameMode == null
                || !mc.gameMode.canHurtPlayer()) return;
        var stamina = gauge.stamina();
        long now = owner.level().getGameTime();
        int points = stamina.available(now);
        int age = owner.tickCount - gaugeTick;
        int trail = gauge.spent() * Math.clamp(12-age, 0, 8) / 8;
        boolean recovering = now > stamina.resumeAt() && points < Stamina.MAX;
        int x = graphics.guiWidth()/2 - 91, y = graphics.guiHeight() - mc.gui.leftHeight;
        mc.gui.leftHeight += 10;
        graphics.drawManaged(() -> StaminaBar.paint(graphics::fill, x, y, points, cost, trail,
                recovering, gauge.denied() && age < 12));
    }

    @SubscribeEvent
    static void display(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (enabled == 0 || !PyrionCombat.HUD.get() || owner==null || mc.player!=owner || mc.options.hideGui || mc.screen!=null || owner.isSpectator()
                || !owner.isAlive() || !mc.options.getCameraType().isFirstPerson()) return;
        int now=owner.tickCount;
        var g=event.getGuiGraphics();
        int x=g.guiWidth()/2, y=g.guiHeight()/2+17;
        if ((enabled & PyrionCombat.STEP) != 0 && ready>now) {
            int n=24*(duration-ready+now)/duration;
            g.fill(x-13,y-1,x+13,y+3,0xb00c1e2a);
            if (n>0) g.fill(x-12,y,x-12+n,y+2,0xff64e0eb);
        }
        if ((enabled & PyrionCombat.COUNTER) == 0) return;
        boolean raised=owner.isUsingItem() && PyrionCompat.isTimingShield(owner.getUseItem())
                && owner.getTicksUsingItem()<5;
        if (raised || counterEnd>now) {
            int w=raised ? 10 : 1+10*(counterEnd-now)/counterDuration;
            int color=raised ? 0xffefffff : 0xffffcd66;
            g.fill(x-10,y-5,x-10+w,y-3,color);
            g.fill(x+10-w,y-5,x+10,y-3,color);
        }
    }
}
