package dev.kansamu.pyrioncombat;

import static dev.kansamu.pyrioncombat.AttackMove.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pyrion")
@PrefixGameTestTemplate(false)
public final class AttackGameTest {
    private static ItemStack item(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("pyrion",path)));
    }

    private static final class Fight {
        final GameTestHelper test;
        final Player p;
        final Mob target;
        final Vec3 start;
        final float damage;
        int serial;

        Fight(GameTestHelper test,String weapon) {
            this(test,weapon,test.makeMockPlayer(GameType.SURVIVAL));
        }

        Fight(GameTestHelper test,String weapon,Player player) {
            this.test=test;
            p=player;
            var feet=test.absolutePos(new BlockPos(2,2,2));
            start=feet.getBottomCenter();
            test.getLevel().setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
            test.getLevel().setBlockAndUpdate(feet.north().below(),Blocks.STONE.defaultBlockState());
            p.setItemInHand(InteractionHand.MAIN_HAND,item(weapon));
            p.setPos(start);
            p.setNoGravity(true);
            p.setYRot(0);
            p.setXRot(0);
            CombatStep.configure(p,PyrionCombat.ALL);
            charge();
            damage=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE);
            target=spawn(0,2);
        }

        Mob spawn(double x,double z) {
            Mob mob=test.spawn(EntityType.HUSK,new BlockPos(2,2,4));
            mob.setPos(start.add(x,0,z));
            mob.setBaby(false);
            mob.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            mob.setNoAi(true);
            mob.setNoGravity(true);
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150);
            mob.setHealth(150);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            return mob;
        }

        void charge() {
            // GameTest mock players are not added to the level's player tick list.
            for (int i=0;i<24;i++) {
                if (p instanceof net.minecraft.server.level.ServerPlayer sp) sp.doTick();
                else p.tick();
            }
            p.setPos(start);
            p.setOnGround(true);
            p.setDeltaMovement(Vec3.ZERO);
            test.assertTrue(p.getAttackStrengthScale(.5f)==1,"Attack did not recharge");
        }

        void basic(AttackMove expected) {
            float health=target.getHealth();
            p.attack(target);
            test.assertTrue(target.getHealth()<health && CombatAttack.current(p)==expected,
                    "Normal attack "+expected+" got "+CombatAttack.current(p)+", damage "+(health-target.getHealth()));
        }

        void tick() { CombatAttack.tick(new PlayerTickEvent.Post(p)); }
        void button(int key) { CombatAttack.input(p,new CombatNetwork.Input(++serial,key)); }
        void tap() { button(1); button(2); tick(); }
        void check(AttackMove move, int points) {
            test.assertTrue(CombatAttack.current(p)==move && CombatStep.stamina(p)==points,
                    "Expected "+move+"/"+points+", got "+CombatAttack.current(p)+"/"+CombatStep.stamina(p));
        }

        void contact(AttackMove move, int points) {
            float health=target.getHealth();
            int wear=p.getMainHandItem().getDamageValue();
            tick();
            tick();
            check(move,points);
            float amount=health-target.getHealth();
            test.assertTrue(Math.abs(amount-move.power*damage)<.01 && p.getMainHandItem().getDamageValue()>wear,
                    "Bad contact "+move+" damage="+amount+" expected="+damage*move.power+" durability="+p.getMainHandItem().getDamageValue());
        }
    }

    @GameTest(template="kiln_test")
    public static void swordBufferRetreatAndRecovery(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_sword");
        f.basic(SLASH);
        f.tap();
        f.check(SLASH,100);
        t.runAfterDelay(9,()->{f.charge();f.tap();f.check(SLASH,100);});
        t.runAfterDelay(12,()->{
            f.tick(); f.check(RETREAT,86);
            float health=f.target.getHealth();
            f.p.attack(f.target);
            t.assertTrue(f.target.getHealth()==health && !CombatStep.attempt(f.p,0),"Paid action overlapped");
        });
        t.runAfterDelay(15,()->{
            f.contact(RETREAT,86);
            t.assertTrue(Math.abs(f.p.getZ()-f.start.z+.8)<.001 && !CombatStep.attempt(f.p,0),"Retreat distance or recovery");
        });
        t.runAfterDelay(17,()->{
            f.tick();
            f.p.setOnGround(true);
            t.assertTrue(CombatStep.attempt(f.p,0) && CombatStep.stamina(f.p)==56,"Recovery did not unlock roll");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void swordThrustDoesNotSweep(GameTestHelper t) {
        var f=new Fight(t,"driven_sword");
        f.basic(SLASH);
        t.runAfterDelay(12,()->{ f.charge(); f.basic(RISE); });
        t.runAfterDelay(24,()->{ f.charge(); f.tap(); f.check(THRUST,78); });
        t.runAfterDelay(28,()->{
            var neighbor=f.spawn(.8,2);
            f.contact(THRUST,78);
            t.assertTrue(neighbor.getHealth()==150,"Single-target thrust added a sweep");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void axeReleaseAtSeven(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_axe");
        f.basic(HACK);
        t.runAfterDelay(20,()->{ f.charge(); f.button(1); f.tick(); f.check(RAISE,100); });
        t.runAfterDelay(27,()->{ f.button(2); f.tick(); f.check(SWEEP,80); });
        t.runAfterDelay(32,()->{
            var near=f.spawn(1,1.6);
            var far=f.spawn(-1,2);
            var outside=f.spawn(-1.5,.7);
            f.contact(SWEEP,80);
            t.assertTrue(Math.abs(150-near.getHealth()-.6*f.damage)<.01 && far.getHealth()==150
                    && outside.getHealth()==150, "Sweep arc, limit or secondary damage");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void axeChargeAndCooldown(GameTestHelper t) {
        var f=new Fight(t,"driven_axe");
        f.basic(HACK);
        t.runAfterDelay(20,()->{ f.charge(); f.button(1); f.tick(); });
        t.runAfterDelay(27,()->{ f.tick(); f.check(RAISE,100); });
        t.runAfterDelay(28,()->{ f.tick(); f.check(CHOP,64); f.button(2); });
        t.runAfterDelay(32,()->f.contact(CHOP,64));
        t.runAfterDelay(41,()->t.assertFalse(CombatStep.attempt(f.p,0),"Short chop recovery"));
        t.runAfterDelay(42,()->{
            t.assertTrue(CombatStep.attempt(f.p,0) && CombatStep.stamina(f.p)==34,"Long chop recovery");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void spearReachAndReturn(GameTestHelper t) {
        var f=new Fight(t,"driven_spear");
        f.target.setPos(f.start.add(0,0,3.8));
        f.basic(JAB);
        t.runAfterDelay(17,()->{ f.charge(); f.tap(); f.check(RETURN,84); });
        t.runAfterDelay(21,()->{
            f.contact(RETURN,84);
            t.assertTrue(Math.abs(f.p.getZ()-f.start.z+1)<.001 && f.p.entityInteractionRange()==4,"Return/reach");
            t.succeed();
        });
    }

    private static Fight diver(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_spear");
        t.setBlock(new BlockPos(2,2,2),Blocks.WATER);
        t.setBlock(new BlockPos(2,3,2),Blocks.WATER);
        f.p.baseTick();
        t.assertTrue(CombatStep.attempt(f.p,CombatStep.LEFT),"Failed water dodge");
        f.check(DIVE,70);
        return f;
    }

    @GameTest(template="kiln_test")
    public static void spearUnderwaterChase(GameTestHelper t) {
        var f=diver(t);
        f.target.setPos(f.start.add(0,0,4.65));
        t.runAfterDelay(8,()->{ f.tap(); f.check(DIVE,70); });
        t.runAfterDelay(9,()->{ f.tap(); f.check(CHASE,50); });
        t.runAfterDelay(12,()->{
            f.contact(CHASE,50);
            t.assertTrue(Math.abs(f.p.getZ()-f.start.z-.8)<.001
                    && dev.kansamu.pyrion.FootworkGameTest.strike(f.p,false),"Chase changed immunity or travel");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void directHitAndCancellation(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_sword");
        f.target.hurt(f.p.damageSources().playerAttack(f.p),1);
        f.check(NONE,100);
        f.p.attack(f.spawn(.9,2));
        f.check(SLASH,100);
        f.p.attack(f.spawn(-.9,2));
        f.check(NONE,100);
        f.charge();
        f.p.attack(f.spawn(1,1));
        f.p.setItemInHand(InteractionHand.MAIN_HAND,item("driven_sword"));
        f.tick(); f.check(NONE,100);
        t.assertTrue(weapon(new ItemStack(Items.IRON_AXE))==Weapon.AXE && weapon(new ItemStack(Items.IRON_PICKAXE))==null
                && weapon(item("driven_bow"))==null,"Vanilla axe or unsupported gear");
        t.succeed();
    }

    @GameTest(template="kiln_test")
    public static void paidWhiffRespectsCover(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_sword");
        f.basic(SLASH);
        t.runAfterDelay(12,()->{f.charge();f.tap();f.check(RETREAT,86);});
        t.runAfterDelay(15,()->{
            t.setBlock(new BlockPos(2,3,3),Blocks.STONE);
            float before=f.target.getHealth();
            f.tick();f.check(RETREAT,86);
            t.assertTrue(f.target.getHealth()==before && f.start.distanceTo(f.p.position())<.001,"Hit through cover");
            t.succeed();
        });
    }
    @GameTest(template="kiln_test")
    public static void swordThirdFreeHit(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_sword");
        f.basic(SLASH);
        t.runAfterDelay(12,()->{f.charge();f.basic(RISE);});
        t.runAfterDelay(24,()->{f.charge();f.basic(CUT);f.tap();f.check(CUT,100);});
        t.runAfterDelay(36,()->{f.charge();f.basic(SLASH);f.check(SLASH,100);t.succeed();});
    }

    @GameTest(template="kiln_test")
    public static void axeCancelAndRoll(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_axe");
        f.basic(HACK);
        t.runAfterDelay(20,()->{f.charge();f.button(1);f.tick();f.check(RAISE,100);});
        t.runAfterDelay(27,()->{
            t.assertTrue(CombatStep.attempt(f.p,0),"Roll did not cancel axe charge");
            f.button(2);f.tick();f.check(NONE,70);
        });
        t.runAfterDelay(28,()->{f.tick();f.check(NONE,70);t.succeed();});
    }

    @GameTest(template="kiln_test")
    public static void noHeavyFallbackAtLowStamina(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_axe");
        f.basic(HACK);
        t.runAfterDelay(20,()->{
            f.charge();CombatStep.spendStamina(f.p,65);f.button(1);f.tick();
        });
        t.runAfterDelay(28,()->{
            f.button(2);f.tick();f.check(NONE,35);
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void spearBrakeConsumesOpening(GameTestHelper t) {
        var f=diver(t);
        t.runAfterDelay(8,()->t.assertTrue(CombatStep.brake(f.p),"Brake failed"));
        t.runAfterDelay(9,()->{f.tap();f.check(NONE,70);t.succeed();});
    }

    @GameTest(template="kiln_test")
    public static void spearSurfaceCancelsChase(GameTestHelper t) {
        var f=diver(t);
        t.runAfterDelay(9,()->{
            f.p.setPos(f.start.add(0,2,0));
            f.p.baseTick();
            f.tap();f.check(NONE,70);t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void spearLastOpening(GameTestHelper t) {
        var f=diver(t);
        t.runAfterDelay(17,()->{f.tap();f.check(CHASE,50);t.succeed();});
    }

    @GameTest(template="kiln_test")
    public static void spearOpeningExpires(GameTestHelper t) {
        var f=diver(t);
        t.runAfterDelay(18,()->{f.tap();f.check(NONE,70);t.succeed();});
    }

    @GameTest(template="kiln_test")
    public static void staggerOrShieldBreaksChain(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_axe");
        f.basic(HACK);
        f.p.hurt(f.p.damageSources().generic(),1);
        f.check(NONE,100);
        t.runAfterDelay(20,()->{
            f.charge();f.basic(HACK);
            f.p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
            f.p.startUsingItem(InteractionHand.OFF_HAND);
            f.p.stopUsingItem();
            f.check(NONE,100);
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void sameTickDodgePriority(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_sword");
        f.basic(SLASH);
        t.runAfterDelay(12,()->{
            f.charge();f.button(1);f.button(2);
            t.assertTrue(CombatStep.attempt(f.p,0),"Roll lost to pending press");
            f.tick();f.check(NONE,70);t.succeed();
        });
    }
    // Use the core's private test fixture only in this test source set. Create the pair
    // at contact and discard both synchronously so their fixed encounter UUIDs never leak.
    private static void duet(Fight f, AttackMove move, float expected) {
        var t=f.test;
        var center=t.absolutePos(new BlockPos(2,2,2));
        f.target.discard();
        t.setBlock(new BlockPos(2,2,2),Blocks.WATER);
        f.p.baseTick();
        f.p.setOnGround(true);
        Mob[] pair=new Mob[2];
        try {
            var factory=dev.kansamu.pyrion.LossaDuoGameTest.class.getDeclaredMethod("marlin",
                    GameTestHelper.class,BlockPos.class,int.class);
            factory.setAccessible(true);
            for (int i=0;i<2;i++) {
                var m=pair[i]=(Mob)factory.invoke(null,t,center,i);
                var configure=m.getClass().getDeclaredMethod("configureDuo",boolean.class);
                configure.setAccessible(true);
                configure.invoke(m,true);
                m.getAttribute(Attributes.ARMOR).setBaseValue(0);
                m.setPos(f.start.add(i==0 ? 0 : 1,0,2));
                t.assertTrue(t.getLevel().addFreshEntity(m),"Failed to add marlin");
            }
            var getTeam=pair[0].getClass().getDeclaredMethod("teamCombat",net.minecraft.server.level.ServerLevel.class);
            getTeam.setAccessible(true);
            var team=getTeam.invoke(pair[0],t.getLevel());
            var guard=team.getClass().getDeclaredMethod("parry",Player.class);
            guard.setAccessible(true);
            guard.invoke(team,f.p);
            float start=pair[0].getHealth();
            f.tick();
            float dealt=start-pair[0].getHealth();
            t.assertTrue(Math.abs(dealt-expected*f.damage)<.01 && pair[1].getHealth()==pair[0].getHealth()
                    && pair[1].invulnerableTime==0,"Duet "+move+" expected "+expected*f.damage+" got "+dealt);
            float hp=pair[1].getHealth();
            pair[1].hurt(f.p.damageSources().playerAttack(f.p),10);
            t.assertTrue(Math.abs(hp-pair[1].getHealth()-10)<.01,"Counter not consumed exactly once");
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        } finally {
            for (Mob mob:pair) if (mob!=null) mob.discard();
        }
        t.succeed();
    }

    @GameTest(template="kiln_test")
    public static void sharedDuetSweep(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_axe");
        f.basic(HACK);
        t.runAfterDelay(20,()->{f.charge();f.tap();f.check(SWEEP,80);});
        t.runAfterDelay(25,()->duet(f,SWEEP,1.35f));
    }

    @GameTest(template="kiln_test")
    public static void sharedDuetHeavy(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_axe");
        f.basic(HACK);
        t.runAfterDelay(20,()->{f.charge();f.button(1);f.tick();});
        t.runAfterDelay(28,()->{f.tick();f.check(CHOP,64);});
        t.runAfterDelay(32,()->duet(f,CHOP,1.55f));
    }

    @GameTest(template="kiln_test")
    public static void sharedDuetThrust(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_sword");
        f.basic(SLASH);
        t.runAfterDelay(12,()->{f.charge();f.basic(RISE);});
        t.runAfterDelay(24,()->{f.charge();f.tap();f.check(THRUST,78);});
        t.runAfterDelay(28,()->duet(f,THRUST,1.35f));
    }

    @GameTest(template="kiln_test")
    public static void livePlayerTicksAndRepeatProtection(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_sword");
        f.basic(SLASH);
        float health=f.target.getHealth();
        for (int i=1;i<=15;i++) {
            int step=i;
            t.runAfterDelay(step,()->{
                if (step==9) {f.button(1); f.button(2);}
                if (step==10) CombatAttack.input(f.p,new CombatNetwork.Input(1,3));
                f.p.tick();
                if (step==12) f.check(RETREAT,86);
                if (step<15) t.assertTrue(health==f.target.getHealth(),"Premature damage");
                else {
                    t.assertTrue(Math.abs(health-f.target.getHealth()-.9f*f.damage)<.01,"Missed natural recovery");
                    t.succeed();
                }
            });
        }
    }
    @GameTest(template="kiln_test")
    public static void spearAlternatesAndRollsOver(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_spear");
        f.basic(JAB);
        t.runAfterDelay(17,()->{f.charge();f.basic(LUNGE);});
        t.runAfterDelay(34,()->{f.charge();f.basic(JAB);f.check(JAB,100);t.succeed();});
    }

    @GameTest(template="kiln_test")
    public static void axeAlternatesAndTimesOut(GameTestHelper t) {
        var f=new Fight(t,"pyrion_steel_axe");
        f.basic(HACK);
        t.runAfterDelay(20,()->{f.charge();f.basic(BACKSWING);});
        t.runAfterDelay(49,()->{f.charge();f.tap();f.check(NONE,100);t.succeed();});
    }

    @GameTest(template="kiln_test")
    public static void sharpnessOnPrimary(GameTestHelper t) {
        // GameTestHelper's plain Player skips the ServerPlayer enchantment damage hook.
        var server=new net.neoforged.neoforge.common.util.FakePlayer(t.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"ComboTest"));
        var f=new Fight(t,"pyrion_steel_sword",server);
        var sharp=t.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);
        f.p.getMainHandItem().enchant(sharp,3);
        f.basic(SLASH);
        t.runAfterDelay(12,()->{f.charge();f.tap();f.check(RETREAT,86);});
        t.runAfterDelay(15,()->{
            float hp=f.target.getHealth();
            f.tick();
            t.assertTrue(Math.abs(hp-f.target.getHealth()-.9f*(f.damage+2))<.01,"Lost Sharpness on primary, got "+(hp-f.target.getHealth())+" base "+f.damage);
            t.succeed();
        });
    }
}
