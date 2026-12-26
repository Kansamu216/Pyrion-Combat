package dev.kansamu.pyrioncombat;

import static dev.kansamu.pyrioncombat.AttackMove.*;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.RegisterEvent;

@GameTestHolder(PyrionCombat.ID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = PyrionCombat.ID)
public final class StandaloneGameTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("fixture", path);
    }

    // Foreign namespace and test-only tags exercise both class and data-driven integration.
    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(Registries.ITEM, helper -> {
            for (var name : new String[]{"custom_edge","custom_blunt","long_knife","adze","pike","plain_sword"})
                helper.register(id(name), new Item(new Item.Properties()));
            for (var name : new String[]{"hybrid","disabled","untagged"})
                helper.register(id(name), new SwordItem(Tiers.IRON, new Item.Properties()
                        .attributes(SwordItem.createAttributes(Tiers.IRON, 3, -2.4f))));
        });
    }

    private static Item fixture(String name) { return BuiltInRegistries.ITEM.get(id(name)); }

    @GameTest(template="arena")
    public static void noCoreOnClasspath(GameTestHelper t) {
        t.assertTrue(!PyrionCompat.LOADED && !ModList.get().isLoaded("curios"), "Loaded optional mods");
        t.assertTrue(StandaloneGameTest.class.getResource("/dev/kansamu/pyrion/BossCombat.class")==null,
                "Compile-only signatures leaked into standalone runtime");
        var p=player(t,Items.IRON_SWORD);
        t.assertFalse(CombatStep.enabled(p,PyrionCombat.COUNTER) || PyrionCompat.isTimingShield(new ItemStack(Items.SHIELD))
                || PyrionCompat.inLandChallenge(p), "Missing encounter offered");
        p.setOnGround(false);
        t.assertFalse(CombatStep.attempt(p,0), "Challenge-only dodge outside challenge");
        t.assertTrue(CombatStep.attempt(p,CombatStep.UP,PyrionCombat.AirMode.EVERYWHERE)
                && CombatStep.stamina(p)==60,"Explicit air dodge denied");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void vanillaCategories(GameTestHelper t) {
        for (Item i : new Item[]{Items.WOODEN_SWORD,Items.STONE_SWORD,Items.IRON_SWORD,Items.GOLDEN_SWORD,
                Items.DIAMOND_SWORD,Items.NETHERITE_SWORD}) t.assertTrue(weapon(new ItemStack(i))==Weapon.SWORD,"Sword "+i);
        for (Item i : new Item[]{Items.WOODEN_AXE,Items.STONE_AXE,Items.IRON_AXE,Items.GOLDEN_AXE,
                Items.DIAMOND_AXE,Items.NETHERITE_AXE}) t.assertTrue(weapon(new ItemStack(i))==Weapon.AXE,"Axe "+i);
        t.assertTrue(weapon(new ItemStack(Items.TRIDENT))==Weapon.SPEAR,"Missing trident");
        for (Item i : new Item[]{Items.BOW,Items.CROSSBOW,Items.MACE,Items.IRON_PICKAXE,Items.IRON_HOE,
                Items.SHIELD,Items.STICK,Items.AIR}) t.assertTrue(weapon(new ItemStack(i))==null,"Unwanted class "+i);
        t.succeed();
    }

    @GameTest(template="arena")
    public static void foreignTagsAndOverrides(GameTestHelper t) {
        for (var name : new String[]{"long_knife","custom_edge","untagged"})
            t.assertTrue(weapon(new ItemStack(fixture(name)))==Weapon.SWORD,"Sword "+name);
        for (var name : new String[]{"adze","custom_blunt"})
            t.assertTrue(weapon(new ItemStack(fixture(name)))==Weapon.AXE,"Axe "+name);
        for (var name : new String[]{"pike","hybrid"})
            t.assertTrue(weapon(new ItemStack(fixture(name)))==Weapon.SPEAR,"Spear "+name);
        for (var name : new String[]{"disabled","plain_sword"})
            t.assertTrue(weapon(new ItemStack(fixture(name)))==null,"Opt-out or ID suffix "+name);
        t.succeed();
    }

    private static final BlockPos FEET=new BlockPos(3,2,3);
    private static Player player(GameTestHelper t, Item item) {
        return player(t,item,GameType.SURVIVAL);
    }

    private static Player player(GameTestHelper t, Item item, GameType type) {
        var p=t.makeMockPlayer(type);
        preparePlayer(t,p,item);
        return p;
    }

    private static ModePlayer switchablePlayer(GameTestHelper t, Item item) {
        var p=new ModePlayer(t);
        preparePlayer(t,p,item);
        return p;
    }

    private static void preparePlayer(GameTestHelper t, Player p, Item item) {
        t.setBlock(FEET.below(),Blocks.STONE);
        t.setBlock(FEET.north().below(),Blocks.STONE);
        p.setNoGravity(true);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));
        CombatStep.configure(p,PyrionCombat.ALL);
        charge(t,p);
    }

    private static final class ModePlayer extends Player {
        private GameType mode=GameType.SURVIVAL;

        ModePlayer(GameTestHelper t) {
            super(t.getLevel(),BlockPos.ZERO,0,new GameProfile(UUID.randomUUID(),"test-mode-player"));
        }

        void setMode(GameType mode) { this.mode=mode; }

        @Override
        public boolean isSpectator() { return mode==GameType.SPECTATOR; }

        @Override
        public boolean isCreative() { return mode.isCreative(); }

        @Override
        public boolean isLocalPlayer() { return true; }
    }

    @GameTest(template="arena")
    public static void creativeActionsAreAvailable(GameTestHelper t) {
        var p=player(t,Items.IRON_SWORD,GameType.CREATIVE);
        var diver=player(t,Items.STICK,GameType.CREATIVE);
        t.setBlock(FEET,Blocks.WATER);
        t.setBlock(FEET.above(),Blocks.WATER);
        diver.baseTick();
        diver.setOnGround(true);
        t.assertTrue(p.isCreative(),"Creative fixture was not creative");
        t.assertTrue(CombatStep.attempt(p,0) && CombatStep.evading(p),"Creative roll was rejected");
        t.assertTrue(CombatStep.stamina(p)==100,"Creative roll consumed stamina");
        t.assertTrue(CombatStep.attempt(diver,CombatStep.UP),"Creative water dodge was rejected");
        t.runAfterDelay(2,()->t.assertTrue(CombatStep.brake(diver)
                && CombatStep.stamina(diver)==100,"Creative brake required survival or stamina"));
        t.runAfterDelay(5,()->t.assertFalse(CombatStep.evading(p),"Creative invulnerability window was extended"));
        t.runAfterDelay(11,()->t.assertFalse(CombatStep.attempt(p,0),"Creative roll cooldown was bypassed"));
        t.runAfterDelay(12,()->{
            t.assertTrue(CombatStep.attempt(p,0),"Creative roll cooldown failed");
            t.assertTrue(CombatStep.stamina(p)==100,"Creative stamina changed");
            t.succeed();
        });
    }

    @GameTest(template="arena")
    public static void creativeModeSwitchRestoresRuntimeState(GameTestHelper t) {
        var p=switchablePlayer(t,Items.STICK);
        t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==70,
                "Survival roll did not establish the source state");
        p.setMode(GameType.CREATIVE);
        t.assertFalse(CombatStep.attempt(p,0),"Creative mode cleared the active cooldown");
        t.runAfterDelay(12,()->{
            int before=CombatStep.stamina(p);
            t.assertTrue(CombatStep.attempt(p,0),"Creative mode did not accept a ready action");
            t.assertTrue(CombatStep.stamina(p)==before,"Creative action changed custom stamina");
            p.setMode(GameType.SURVIVAL);
            t.assertFalse(CombatStep.attempt(p,0),"Returning to survival cleared the cooldown");
        });
        t.runAfterDelay(24,()->{
            int before=CombatStep.stamina(p);
            t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==before-30,
                    "Returning to survival did not restore stamina charging: creative="
                            +p.isCreative()+" stamina="+CombatStep.stamina(p)+" before="+before);
            t.succeed();
        });
    }

    @GameTest(template="arena")
    public static void creativeTechniquesAreAvailable(GameTestHelper t) {
        var p=player(t,Items.IRON_SWORD,GameType.CREATIVE);
        var target=husk(t);
        int recovery=(int)Math.ceil(p.getCurrentItemAttackStrengthDelay()-.5f);
        p.attack(target);
        t.assertTrue(CombatAttack.current(p)==SLASH,"Creative opener was rejected");
        t.runAfterDelay(recovery,()->{
            charge(t,p);
            tap(p);
            t.assertTrue(CombatAttack.current(p)==RETREAT
                    && CombatStep.stamina(p)==100,"Creative technique required stamina");
            t.assertFalse(CombatStep.attempt(p,0),"Creative technique bypassed its lock");
            t.runAfterDelay(RETREAT.hit,()->{
                CombatAttack.tick(new PlayerTickEvent.Post(p));
                t.assertTrue(target.getHealth()<120,"Creative technique did not resolve");
                t.succeed();
            });
        });
    }

    private static void charge(GameTestHelper t,Player p) {
        p.setPos(t.absolutePos(FEET).getBottomCenter());
        for (int i=0;i<28;i++) p.tick();
        p.setPos(t.absolutePos(FEET).getBottomCenter());
        p.setYRot(0);
        p.setXRot(0);
        p.setOnGround(true);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static Mob husk(GameTestHelper t) {
        var mob=t.spawn(EntityType.HUSK,FEET.south(2));
        mob.setBaby(false);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(120);
        mob.setHealth(120);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) mob.setItemSlot(slot,ItemStack.EMPTY);
        return mob;
    }

    @GameTest(template="arena")
    public static void tripleRoll(GameTestHelper t) {
        var p=player(t,Items.STICK);
        t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==70,"First roll");
        t.runAfterDelay(12,()->t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==40,"Second roll"));
        t.runAfterDelay(24,()->t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==10,"Third roll"));
        t.runAfterDelay(36,()->{
            t.assertTrue(!CombatStep.attempt(p,0) && CombatStep.stamina(p)==10,"Fourth roll");
            t.succeed();
        });
    }

    @GameTest(template="arena")
    public static void rollInputQueueAtCooldownBoundary(GameTestHelper t) {
        var p=player(t,Items.STICK);
        t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==70,"First roll");
        t.runAfterDelay(9,()->{
            t.assertFalse(CombatStep.attempt(p,0),"Early roll should be buffered");
            t.assertFalse(CombatStep.attempt(p,0),"Duplicate buffered roll was accepted");
            t.assertTrue(CombatStep.stamina(p)==70,"Buffered roll spent stamina early");
        });
        t.runAfterDelay(12,()->{
            CombatStep.tick(new PlayerTickEvent.Post(p));
            t.assertTrue(CombatStep.stamina(p)==40,"Buffered roll did not execute at cooldown end");
            t.assertTrue(CombatStep.evading(p),"Buffered roll missed its invulnerability window");
            t.succeed();
        });
    }

    @GameTest(template="arena")
    public static void waterInputQueueAtCooldownBoundary(GameTestHelper t) {
        var p=player(t,Items.STICK);
        t.setBlock(FEET,Blocks.WATER);
        t.setBlock(FEET.above(),Blocks.WATER);
        p.baseTick();
        p.setOnGround(true);
        t.assertTrue(CombatStep.attempt(p,CombatStep.UP) && CombatStep.stamina(p)==70,
                "First water dodge");
        p.setDeltaMovement(Vec3.ZERO);
        t.runAfterDelay(7,()->{
            t.assertFalse(CombatStep.attempt(p,CombatStep.UP),"Early water dodge should be buffered");
            t.assertFalse(CombatStep.attempt(p,CombatStep.UP),"Duplicate buffered water dodge was accepted");
            t.assertTrue(CombatStep.stamina(p)==70,"Buffered water dodge spent stamina early");
        });
        t.runAfterDelay(10,()->{
            CombatStep.tick(new PlayerTickEvent.Post(p));
            t.assertTrue(CombatStep.actionFor(p)==CombatNetwork.WATER_DODGE,"Water dodge left water state");
            t.assertTrue(CombatStep.stamina(p)==40,"Buffered water dodge did not execute at cooldown end");
            t.assertTrue(CombatStep.evading(p),"Buffered water dodge missed its invulnerability window");
            t.succeed();
        });
    }

    @GameTest(template="arena")
    public static void counterResultInterface(GameTestHelper t) {
        Object duel = new Object();
        long now = t.getLevel().getGameTime();
        Counter success = new Counter(duel, now, 4);
        t.assertTrue(success.active(now) && success.reserve(duel, now), "Guard window did not open");
        t.assertTrue(success.pending(), "Guard reservation was not pending");
        t.assertTrue(success.finish(true)==GuardResult.RIPOSTE && !success.active(now),
                "Successful riposte did not consume the opportunity");

        Counter failure = new Counter(duel, now, 4);
        t.assertTrue(failure.active(now) && failure.reserve(duel, now), "Failure window did not open");
        t.assertTrue(failure.finish(false)==GuardResult.FAILURE && failure.active(now+1),
                "Failed exchange closed the damage window early");
        t.assertTrue(failure.active(now+3) && !failure.active(now+4),
                "Guard damage window duration was incorrect");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void guardFeedbackCurves(GameTestHelper t) {
        t.assertTrue(GuardFeedbackVisuals.duration(GuardResult.SUCCESS)==7,
                "Guard success feedback duration changed");
        t.assertTrue(GuardFeedbackVisuals.duration(GuardResult.RIPOSTE)==8,
                "Riposte feedback duration changed");
        t.assertTrue(GuardFeedbackVisuals.duration(GuardResult.FAILURE)==4,
                "Guard failure feedback duration changed");
        t.assertTrue(GuardFeedbackVisuals.pulse(GuardResult.SUCCESS, 3)>0,
                "Successful guard had no impact pulse");
        t.assertTrue(GuardFeedbackVisuals.cameraRoll(GuardResult.SUCCESS, 3)>0,
                "Successful guard had no positive camera roll");
        t.assertTrue(GuardFeedbackVisuals.cameraRoll(GuardResult.RIPOSTE, 3)<0,
                "Riposte did not reverse camera roll");
        t.assertTrue(GuardFeedbackVisuals.guardArmWeight(GuardResult.FAILURE, 2)>0,
                "Failed guard had no hand feedback");
        t.assertTrue(GuardFeedbackVisuals.firstPersonRenderable(GuardResult.SUCCESS, 3, true, true),
                "Matching shield hand did not render guard feedback");
        t.assertFalse(GuardFeedbackVisuals.firstPersonRenderable(GuardResult.SUCCESS, 3, false, true)
                || GuardFeedbackVisuals.firstPersonRenderable(GuardResult.SUCCESS, 3, true, false),
                "Guard feedback crossed a different hand or non-shield item");
        t.assertTrue(GuardFeedbackVisuals.pulse(GuardResult.SUCCESS, 7)==0
                && GuardFeedbackVisuals.cameraPitch(GuardResult.NONE, 1)==0,
                "Guard feedback curve remained active outside its window");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void restrictedStatesRejectCombat(GameTestHelper t) {
        var p=player(t,Items.IRON_SWORD);
        var target=husk(t);
        p.getAbilities().flying=true;
        t.assertFalse(CombatStep.attempt(p,0),"Flying player rolled");
        p.attack(target);
        t.assertTrue(CombatAttack.current(p)==NONE,"Flying player attacked");
        p.getAbilities().flying=false;
        t.assertTrue(CombatStep.attempt(p,0),"Grounded player remained blocked");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void evadeHostileMeleeOnly(GameTestHelper t) {
        var p=player(t,Items.STICK);
        var mob=husk(t);
        var hit=p.damageSources().mobAttack(mob);
        t.assertTrue(CombatStep.attempt(p,0) && !p.hurt(hit,3) && p.getHealth()==20,"First tick");
        t.runAfterDelay(4,()->t.assertFalse(p.hurt(hit,3),"Early expiry"));
        t.runAfterDelay(5,()->{
            t.assertTrue(p.hurt(hit,3) && p.getHealth()<20,"Extended immunity");
            t.succeed();
        });
    }

    @GameTest(template="arena")
    public static void hazardsPvpAndOptOut(GameTestHelper t) {
        var p=player(t,Items.STICK);
        var mob=husk(t);
        var other=t.makeMockPlayer(GameType.SURVIVAL);
        t.assertTrue(CombatStep.attempt(p,0), "Roll");
        t.assertTrue(p.hurt(p.damageSources().fall(),2), "Fall immunity");
        p.invulnerableTime=0;
        t.assertTrue(p.hurt(p.damageSources().playerAttack(other),2), "PvP immunity");
        p.invulnerableTime=0;
        t.assertTrue(p.hurt(p.damageSources().arrow(new net.minecraft.world.entity.projectile.Arrow(
                EntityType.ARROW,t.getLevel()),mob),2),"Arrow immunity");
        p.invulnerableTime=0;
        CombatStep.configure(p,0);
        t.assertTrue(p.hurt(p.damageSources().mobAttack(mob),2),"Kept immunity after opt-out");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void swordRetreat(GameTestHelper t) { technique(t,Items.IRON_SWORD,SLASH,RETREAT); }

    @GameTest(template="arena")
    public static void axeSweep(GameTestHelper t) { technique(t,Items.IRON_AXE,HACK,SWEEP); }

    @GameTest(template="arena")
    public static void tridentReturn(GameTestHelper t) { technique(t,Items.TRIDENT,JAB,RETURN); }

    @GameTest(template="arena")
    public static void taggedModSpear(GameTestHelper t) { technique(t,fixture("hybrid"),JAB,RETURN); }

    private static void tap(Player p) {
        CombatAttack.input(p,new CombatNetwork.Input(1,CombatNetwork.Input.PRESS));
        CombatAttack.input(p,new CombatNetwork.Input(2,CombatNetwork.Input.RELEASE));
        CombatAttack.tick(new PlayerTickEvent.Post(p));
    }

    private static void technique(GameTestHelper t,Item item,AttackMove opener,AttackMove finisher) {
        var p=player(t,item);
        var target=husk(t);
        int recovery=(int)Math.ceil(p.getCurrentItemAttackStrengthDelay()-.5f);
        p.attack(target);
        t.assertTrue(CombatAttack.current(p)==opener && CombatStep.stamina(p)==100,"Bad opener "+item);
        float before=target.getHealth();
        int wear=p.getMainHandItem().getDamageValue();
        t.runAfterDelay(recovery,()->{
            charge(t,p);
            tap(p);
            t.assertTrue(CombatAttack.current(p)==finisher && CombatStep.stamina(p)==100-finisher.cost,"Failed "+finisher);
        });
        t.runAfterDelay(recovery+finisher.hit,()->{
            CombatAttack.tick(new PlayerTickEvent.Post(p));
            t.assertTrue(target.getHealth()<before && p.getMainHandItem().getDamageValue()>wear,"Hit and wear "+finisher);
            t.succeed();
        });
    }

    @GameTest(template="arena")
    public static void attackDescriptorPhases(GameTestHelper t) {
        var descriptor=AttackDescriptor.from(THRUST);
        t.assertTrue(descriptor.id().equals("thrust") && descriptor.cost()==THRUST.cost,
                "Attack descriptor identity changed");
        t.assertTrue(descriptor.phaseAt(0)==AttackDescriptor.Phase.WINDUP,
                "Attack did not begin in windup");
        t.assertTrue(descriptor.phaseAt(THRUST.hit)==AttackDescriptor.Phase.CONTACT,
                "Attack contact phase moved");
        t.assertTrue(descriptor.phaseAt(THRUST.hit+1)==AttackDescriptor.Phase.RECOVERY,
                "Attack did not enter recovery");
        t.assertTrue(descriptor.phaseAt(THRUST.duration)==AttackDescriptor.Phase.NONE
                && descriptor.feedbackId().equals("pyrion_combat:thrust_contact"),
                "Attack descriptor remained active after duration");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void combatImpactResults(GameTestHelper t) {
        var p=player(t,Items.IRON_SWORD);
        var target=husk(t);
        p.attack(target);
        var descriptor=CombatAttack.descriptor(p);
        t.assertTrue(descriptor.id().equals("slash") && CombatAttack.phase(p)==AttackDescriptor.Phase.WINDUP,
                "Server did not expose the active attack descriptor");
        charge(t,p);
        var impactTarget=husk(t);
        var landed=CombatAttack.impact(p,impactTarget,true);
        t.assertTrue(landed.landed() && landed.target()==impactTarget && landed.damage()>0
                && landed.phase()==AttackDescriptor.Phase.CONTACT,
                "Server impact did not report the landed hit: landed="+landed.landed()
                        +" target="+(landed.target()==impactTarget)+" damage="+landed.damage()
                        +" phase="+landed.phase()+" health="+impactTarget.getHealth());
        var miss=CombatAttack.impact(p,null,false);
        t.assertFalse(miss.landed() || miss.target()!=null,
                "Server miss was reported as a hit");
        t.assertTrue(miss.feedbackId().equals(landed.feedbackId()),
                "Miss changed the attack feedback contract");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void combatImpactAdapterDispatch(GameTestHelper t) {
        var p=player(t,Items.IRON_SWORD);
        var target=husk(t);
        var impact=new AttackImpact(p,target,AttackDescriptor.from(SLASH),
                AttackDescriptor.Phase.CONTACT,true,4.0f);
        var seen=new int[3];
        CombatImpactAdapter.Listener boss=i->{
            t.assertTrue(i==impact && i.target()==target && i.landed(),
                    "Boss adapter changed the authoritative impact");
            seen[0]++;
        };
        CombatImpactAdapter.Listener skill=i->{
            t.assertTrue(i.attack()==impact.attack() && i.phase()==AttackDescriptor.Phase.CONTACT,
                    "Skill adapter lost attack phase data");
            seen[1]++;
        };
        CombatImpactAdapter.Listener effects=i->{
            t.assertTrue(i.feedbackId().equals(impact.feedbackId()) && i.damage()==impact.damage(),
                    "Effect adapter lost feedback data");
            seen[2]++;
        };
        t.assertTrue(CombatImpactAdapter.register(CombatImpactAdapter.Channel.BOSS_AI,boss)
                && CombatImpactAdapter.register(CombatImpactAdapter.Channel.SKILL,skill)
                && CombatImpactAdapter.register(CombatImpactAdapter.Channel.EFFECT,effects),
                "Impact adapters did not register");
        CombatImpactAdapter.publish(impact);
        t.assertTrue(seen[0]==1 && seen[1]==1 && seen[2]==1,
                "Impact was not delivered once to each adapter channel: "+seen[0]+","+seen[1]+","+seen[2]
                        +" client="+p.level().isClientSide+" attacker="+(impact.attacker()==p)
                        +" landed="+impact.landed()+" damage="+impact.damage()+" attack="+impact.attack().id());
        t.assertTrue(CombatImpactAdapter.unregister(CombatImpactAdapter.Channel.BOSS_AI,boss)
                && CombatImpactAdapter.unregister(CombatImpactAdapter.Channel.SKILL,skill)
                && CombatImpactAdapter.unregister(CombatImpactAdapter.Channel.EFFECT,effects),
                "Impact adapters did not unregister");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void combatImpactAdapterIsolation(GameTestHelper t) {
        var p=player(t,Items.IRON_SWORD);
        var miss=CombatAttack.impact(p,null,false);
        var seen=new int[1];
        CombatImpactAdapter.Listener failing=i->{ throw new IllegalStateException("optional adapter failure"); };
        CombatImpactAdapter.Listener healthy=i->{
            t.assertFalse(i.landed() || i.target()!=null,
                    "Adapter changed the server-confirmed miss");
            seen[0]++;
        };
        t.assertTrue(CombatImpactAdapter.register(CombatImpactAdapter.Channel.BOSS_AI,failing)
                && CombatImpactAdapter.register(CombatImpactAdapter.Channel.EFFECT,healthy),
                "Impact isolation adapters did not register");
        CombatImpactAdapter.publish(miss);
        t.assertTrue(seen[0]==1,
                "A failing optional adapter interrupted the remaining channels");
        CombatImpactAdapter.unregister(CombatImpactAdapter.Channel.BOSS_AI,failing);
        CombatImpactAdapter.unregister(CombatImpactAdapter.Channel.EFFECT,healthy);
        t.succeed();
    }

    @GameTest(template="arena")
    public static void impactFeedbackPacketContract(GameTestHelper t) {
        var packet=new CombatNetwork.ImpactFeedback(7,-1,AttackDescriptor.Phase.CONTACT.ordinal(),
                "pyrion_combat:slash_contact",true,4.5f);
        t.assertTrue(packet.actor()==7 && packet.target()==-1
                && packet.phase()==AttackDescriptor.Phase.CONTACT.ordinal()
                && packet.feedbackId().equals("pyrion_combat:slash_contact")
                && packet.landed() && packet.damage()==4.5f,
                "Impact feedback packet lost a result field");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void impactFeedbackVisuals(GameTestHelper t) {
        t.assertTrue(ImpactFeedbackVisuals.duration(true)==4 && ImpactFeedbackVisuals.duration(false)==2,
                "Impact feedback durations changed");
        t.assertTrue(ImpactFeedbackVisuals.pulse(true,1)>0
                && ImpactFeedbackVisuals.pulse(false,0)>0
                && ImpactFeedbackVisuals.pulse(true,ImpactFeedbackVisuals.duration(true))==0,
                "Impact feedback pulse window is not deterministic");
        t.assertTrue(ImpactFeedbackVisuals.handRecoil(true,1)>ImpactFeedbackVisuals.handRecoil(false,0)
                && ImpactFeedbackVisuals.modelRecoil(true,1)>ImpactFeedbackVisuals.modelRecoil(false,0),
                "First and third person impact recoil lost hit strength");
        t.assertTrue(ImpactFeedbackVisuals.particleCount(true)>ImpactFeedbackVisuals.particleCount(false),
                "Landed impacts did not receive stronger particle feedback");
        t.assertTrue(ImpactFeedbackVisuals.soundVolume(true)>0 && ImpactFeedbackVisuals.soundPitch(true)>0
                && ImpactFeedbackVisuals.clientSoundAllowed(true,"pyrion_combat:slash_contact")
                && !ImpactFeedbackVisuals.clientSoundAllowed(false,"pyrion_combat:slash_contact")
                && !ImpactFeedbackVisuals.clientSoundAllowed(true,"pyrion_combat:sweep_contact"),
                "Impact audio feedback would duplicate a server sweep or play on a miss");
        t.assertTrue(ImpactFeedbackVisuals.firstPersonAttackAllowed(true,true,true,false)
                && !ImpactFeedbackVisuals.firstPersonAttackAllowed(true,true,true,true)
                && !ImpactFeedbackVisuals.firstPersonAttackAllowed(true,false,true,false),
                "First person attack rendering crossed the shield or feature gate");
        t.assertTrue(ImpactFeedbackVisuals.thirdPersonImpactAllowed(true,false)
                && !ImpactFeedbackVisuals.thirdPersonImpactAllowed(true,true)
                && !ImpactFeedbackVisuals.thirdPersonImpactAllowed(false,false),
                "Third person impact recoil crossed the dodge or pose gate");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void tridentThrowInterruptsMelee(GameTestHelper t) {
        var p=player(t,Items.TRIDENT);
        p.attack(husk(t));
        t.assertTrue(CombatAttack.current(p)==JAB,"Missing trident opener");
        p.getMainHandItem().use(t.getLevel(),p,InteractionHand.MAIN_HAND);
        t.assertTrue(p.isUsingItem() && CombatAttack.current(p)==NONE,"Throw failed to cancel jab");
        for (int i=0;i<12;i++) p.tick();
        p.releaseUsingItem();
        var spears=t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.ThrownTrident.class,
                p.getBoundingBox().inflate(2));
        t.assertTrue(p.getMainHandItem().isEmpty() && spears.size()==1 && CombatStep.stamina(p)==100,
                "Throw duplicated, lost, or charged as a technique");
        t.succeed();
    }

    @GameTest(template="arena")
    public static void waterTridentChase(GameTestHelper t) {
        var p=player(t,Items.TRIDENT);
        var target=husk(t);
        t.setBlock(FEET,Blocks.WATER);
        t.setBlock(FEET.above(),Blocks.WATER);
        p.baseTick();
        t.assertTrue(CombatStep.attempt(p,CombatStep.UP) && CombatAttack.current(p)==DIVE
                && CombatStep.stamina(p)==70 && p.getDeltaMovement().y>0,"Water setup");
        t.runAfterDelay(9,()->{
            tap(p);
            t.assertTrue(CombatAttack.current(p)==CHASE && CombatStep.stamina(p)==50,"Chase cost or window");
        });
        t.runAfterDelay(12,()->{
            CombatAttack.tick(new PlayerTickEvent.Post(p));
            t.assertTrue(target.getHealth()<120,"Chase contact");
            t.succeed();
        });
    }
}
