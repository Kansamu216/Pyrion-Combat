package dev.kansamu.pyrioncombat;

import static dev.kansamu.pyrioncombat.AttackMove.*;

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
        var p=t.makeMockPlayer(GameType.SURVIVAL);
        t.setBlock(FEET.below(),Blocks.STONE);
        t.setBlock(FEET.north().below(),Blocks.STONE);
        p.setNoGravity(true);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));
        CombatStep.configure(p,PyrionCombat.ALL);
        charge(t,p);
        return p;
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
