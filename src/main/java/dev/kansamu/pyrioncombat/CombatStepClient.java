package dev.kansamu.pyrioncombat;

import dev.kansamu.pyrion.BossCombat;
import dev.kansamu.pyrion.PlayerPoseEvent;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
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

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) { event.register(STEP); }

    static int points() {
        return gauge == null || owner == null ? Stamina.MAX : gauge.stamina().available(owner.level().getGameTime());
    }

    static boolean active(int flag) { return (enabled & flag) != 0; }

    private static void track(LocalPlayer player) {
        if (owner==player) return;
        owner=player;
        gauge = null;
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

    @SubscribeEvent
    static void pose(PlayerPoseEvent event) {
        if (event.player != owner || !canAnimate()) return;
        float waterAge = event.age - waterStart;
        if (waterAge >= 0 && waterAge < 8 && PyrionCombat.WATER_POSE.get()) {
            waterDodge(event, waterAge);
            return;
        }
        float u = rollProgress(event.age);
        if (u == 0) return;
        var model = event.model;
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

    // One push, glide and recovery over the current swimming pose. Keep the
    // player's head, held shield, attack arm and camera under normal control.
    private static void waterDodge(PlayerPoseEvent event, float age) {
        var model = event.model;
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
        if (!press || (enabled & PyrionCombat.STEP) == 0 || mc.screen != null
                || mc.getOverlay() != null || mc.isPaused()) return;
        if (owner.tickCount < brakeEnd) {
            connection.send(new CombatNetwork.Request(CombatNetwork.Request.BRAKE));
            return;
        }
        var k=mc.options;
        int keys=(k.keyUp.isDown()?CombatStep.FORWARD:0) | (k.keyDown.isDown()?CombatStep.BACK:0)
                | (k.keyLeft.isDown()?CombatStep.LEFT:0) | (k.keyRight.isDown()?CombatStep.RIGHT:0)
                | (k.keyJump.isDown()?CombatStep.UP:0) | (k.keyShift.isDown()?CombatStep.DOWN:0);
        lastStepInput = owner.tickCount;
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
        boolean raised=owner.isUsingItem() && BossCombat.isTimingShield(owner.getUseItem())
                && owner.getTicksUsingItem()<5;
        if (raised || counterEnd>now) {
            int w=raised ? 10 : 1+10*(counterEnd-now)/counterDuration;
            int color=raised ? 0xffefffff : 0xffffcd66;
            g.fill(x-10,y-5,x-10+w,y-3,color);
            g.fill(x+10-w,y-5,x+10,y-3,color);
        }
    }
}
