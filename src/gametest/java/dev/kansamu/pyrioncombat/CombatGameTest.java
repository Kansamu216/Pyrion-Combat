package dev.kansamu.pyrioncombat;

import dev.kansamu.pyrion.FootworkGameTest;
import dev.kansamu.pyrion.LossaDuoGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pyrion")
@PrefixGameTestTemplate(false)
public final class CombatGameTest {
    private static void enable(Player p) { CombatStep.configure(p, PyrionCombat.ALL); }

    @GameTest(template="kiln_test")
    public static void swimAxesAndGroundMovement(GameTestHelper t) {
        for (int i=0;i<64;i++) {
            var land=CombatStep.direction(i,55,40,false);
            var dive=CombatStep.direction(i,55,40,true);
            t.assertTrue(Math.abs(land.length()-1)<.00001 && land.y==0
                    && Math.abs(dive.length()-1)<.00001,"Invalid diagonal speed");
        }
        t.assertTrue(CombatStep.direction(CombatStep.LEFT,0,0,false).x>.99
                && CombatStep.direction(CombatStep.RIGHT,0,0,false).x<-.99
                && CombatStep.direction(0,0,90,true).z<-.99
                && CombatStep.direction(CombatStep.FORWARD,0,50,true).y<-.65
                && CombatStep.direction(CombatStep.UP,0,75,true).y>.99
                && CombatStep.direction(CombatStep.DOWN,0,-75,true).y<-.99,"Inverted control");
        var p=t.makeMockPlayer(GameType.SURVIVAL);
        var feet=t.absolutePos(new BlockPos(2,2,2));
        t.getLevel().setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        p.setPos(feet.getBottomCenter());
        enable(p);
        p.setOnGround(false);
        t.assertFalse(CombatStep.attempt(p,1),"Air step");
        p.setOnGround(true);
        t.assertTrue(!CombatStep.attempt(p,64) && CombatStep.attempt(p,1)
                && p.getDeltaMovement().y==0 && p.hurtMarked,"Ground dash rejected");
        t.succeed();
    }

    @GameTest(template="kiln_test")
    public static void rollWhileWadingDodgeOnPoolFloor(GameTestHelper t) {
        var feet=t.absolutePos(new BlockPos(2,2,2));
        var world=t.getLevel();
        world.setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(feet,Blocks.WATER.defaultBlockState());
        var p=t.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(feet.getBottomCenter());
        p.baseTick();
        p.setOnGround(true);
        enable(p);
        t.assertTrue(p.isInWaterOrBubble() && CombatStep.actionFor(p)==CombatNetwork.ROLL
                && CombatStep.attempt(p,CombatStep.UP) && p.getDeltaMovement().y==0,
                "Shallow water with firm footing should roll horizontally");
        t.assertTrue(CombatStep.stamina(p)==70,"Wading should cost one roll");
        world.setBlockAndUpdate(feet.above(),Blocks.WATER.defaultBlockState());
        var diver=t.makeMockPlayer(GameType.SURVIVAL);
        diver.setPos(feet.getBottomCenter());
        diver.baseTick();
        diver.setOnGround(true);
        enable(diver);
        t.assertTrue(CombatStep.actionFor(diver)==CombatNetwork.WATER_DODGE
                && CombatStep.attempt(diver,CombatStep.UP) && diver.getDeltaMovement().y>.65,
                "Standing on the pool floor should allow vertical dodging");
        t.runAfterDelay(3,()->{
            diver.setPos(feet.above(2).getBottomCenter());
            diver.baseTick();
            diver.setOnGround(false);
            t.assertTrue(CombatStep.actionFor(diver)==CombatNetwork.AIR && !CombatStep.brake(diver)
                    && !CombatStep.attempt(diver,0,PyrionCombat.AirMode.EVERYWHERE),
                    "Surface crossing retained water braking or reset cooldown");
            t.assertTrue(CombatStep.stamina(diver)==70,"Leaving water changed the dodge cost");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void dodgeSpacingAndHazards(GameTestHelper t) {
        var world=t.getLevel();
        var center=t.absolutePos(new BlockPos(2,2,2));
        world.setBlockAndUpdate(center,Blocks.WATER.defaultBlockState());
        var p=t.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(center.getBottomCenter());
        p.baseTick();
        enable(p);
        t.assertTrue(p.isInWaterOrBubble() && CombatStep.attempt(p,CombatStep.UP)
                && p.getDeltaMovement().y>.65 && !CombatStep.attempt(p,CombatStep.DOWN),"Invalid dive impulse");
        t.assertFalse(FootworkGameTest.strike(p,false),"Dodged hit landed");
        t.assertFalse(FootworkGameTest.strike(p,true,true),"Dodge missed an unblockable impact");
        t.assertTrue(FootworkGameTest.strike(p,true),"Dodged arena hazard in place");
        p.invulnerableTime=0;
        t.runAfterDelay(4, ()->t.assertFalse(FootworkGameTest.strike(p,false),"Lost final evade tick"));
        t.runAfterDelay(5, ()->t.assertTrue(FootworkGameTest.strike(p,false)
                && !CombatStep.attempt(p,1),"Protection or recharge exceeded contract"));
        t.runAfterDelay(9,()->t.assertTrue(!CombatStep.brake(p)
                && !CombatStep.attempt(p,CombatStep.DOWN) && CombatStep.stamina(p)==70,
                "Last recovery tick accepted braking or a new dodge"));
        t.runAfterDelay(10,()->{
            t.assertTrue(CombatStep.attempt(p,CombatStep.DOWN) && CombatStep.stamina(p)==40,
                    "Water dodge unavailable after ten ticks");
            t.succeed();
        });
    }


    @GameTest(template="kiln_test")
    public static void enhancedGuard(GameTestHelper t) {
        LossaDuoGameTest.checkGuard(t, CombatGameTest::enable, true);
    }

    @GameTest(template="kiln_test")
    public static void enhancedWaterBlade(GameTestHelper t) {
        FootworkGameTest.checkBlade(t, CombatGameTest::enable, true);
    }

    @GameTest(template="kiln_test")
    public static void optionalChannelsAndOptOut(GameTestHelper t) {
        var types=java.util.List.of(CombatNetwork.Request.TYPE.id(), CombatNetwork.Feedback.TYPE.id(),
                CombatNetwork.Preferences.TYPE.id(), CombatNetwork.Gauge.TYPE.id());
        t.assertTrue(CombatNetwork.complete(types::contains), "Capabilities rejected");
        for (var missing : types)
            t.assertFalse(CombatNetwork.complete(id -> !missing.equals(id)), "Missing " + missing);
        var p=t.makeMockPlayer(GameType.SURVIVAL);
        var feet=t.absolutePos(new BlockPos(2,2,2));
        t.getLevel().setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        p.setPos(feet.getBottomCenter());
        p.setOnGround(true);
        t.assertFalse(CombatStep.attempt(p,0),"Accepted before handshake");
        CombatStep.configure(p,0);
        t.assertFalse(CombatStep.attempt(p,0),"Opt-out ignored");
        enable(p);
        t.assertTrue(CombatStep.attempt(p,0),"Enabled input rejected");
        CombatStep.configure(p,0);
        t.assertTrue(FootworkGameTest.strike(p,false),"Opt-out left immunity active");
        enable(p);
        t.assertFalse(CombatStep.attempt(p,0),"Settings reset cooldown");
        t.succeed();
    }

    @GameTest(template="kiln_test")
    public static void counterBoundaries(GameTestHelper t) {
        t.assertTrue(Counter.duration(2)==18 && Counter.duration(12.1f)==21
                && Counter.duration(50)==32,"Wrong weapon recovery");
        var window=new Counter(null,100,21);
        t.assertTrue(!window.active(99) && window.active(120) && !window.active(121),"Expired counter");
        t.assertTrue(window.reserve(null,100) && !window.reserve(null,100),"Nested counter");
        window.finish(false);
        t.assertTrue(window.reserve(null,101),"Rejected attack spent counter");
        window.finish(true);
        t.assertFalse(window.reserve(null,102),"Counter consumed twice");
        t.succeed();
    }

    @GameTest(template="kiln_test")
    public static void collisionAndLandCooldown(GameTestHelper t) {
        var p=t.makeMockPlayer(GameType.SURVIVAL);
        var feet=t.absolutePos(new BlockPos(2,2,2));
        var world=t.getLevel();
        world.setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(feet.south(),Blocks.STONE.defaultBlockState());
        p.setPos(feet.getBottomCenter().add(0,0,.18));
        p.setOnGround(true);
        p.setYRot(0);
        enable(p);
        t.assertFalse(CombatStep.attempt(p,CombatStep.FORWARD),"Wall granted a free evade");
        t.assertTrue(CombatStep.stamina(p)==100,"Blocked movement consumed stamina");
        t.assertTrue(CombatStep.attempt(p,CombatStep.BACK),"Blocked attempt spent cooldown");
        t.runAfterDelay(11,()->t.assertFalse(CombatStep.attempt(p,0),"Early land dodge"));
        t.runAfterDelay(12,()->{
            t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==40,"Late land dodge");
            t.succeed();
        });
    }
    @GameTest(template="kiln_test")
    public static void oneAirDodgePerJump(GameTestHelper t) {
        var player=t.makeMockPlayer(GameType.SURVIVAL);
        var feet=t.absolutePos(new BlockPos(2,2,2));
        player.setPos(feet.getBottomCenter());
        player.setOnGround(false);
        player.fallDistance=7;
        enable(player);
        var everywhere=PyrionCombat.AirMode.EVERYWHERE;
        t.assertFalse(CombatStep.attempt(player,CombatStep.UP),"Air dodge outside a challenge");
        t.assertTrue(CombatStep.attempt(player,CombatStep.UP | CombatStep.FORWARD,everywhere)
                && player.getDeltaMovement().y>0 && player.getDeltaMovement().y<=.42
                && player.fallDistance==7, "Unbounded lift or fall reset");
        t.runAfterDelay(3,()->{
            player.setDeltaMovement(.6,-.35,0);
            t.assertTrue(CombatStep.stamina(player)==60,"Air dodge cost");
            t.assertTrue(CombatStep.brake(player) && player.getDeltaMovement().y==-.35
                    && player.getDeltaMovement().x<.1 && !CombatStep.brake(player),"Air brake changed gravity");
        });
        t.runAfterDelay(14,()->{
            t.assertFalse(CombatStep.attempt(player,0,everywhere),"Air charge replenished mid-flight");
            t.getLevel().setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
            player.setOnGround(true);
            CombatStep.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            player.setOnGround(false);
            player.setPos(feet.above().getBottomCenter());
            t.assertTrue(CombatStep.attempt(player,CombatStep.DOWN,everywhere)
                    && player.getDeltaMovement().y<-.6 && CombatStep.stamina(player)==20, "Landing failed to restore dive");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void swimBrakeExitsEvasion(GameTestHelper t) {
        var player=t.makeMockPlayer(GameType.SURVIVAL);
        var feet=t.absolutePos(new BlockPos(2,2,2));
        t.getLevel().setBlockAndUpdate(feet,Blocks.WATER.defaultBlockState());
        player.setPos(feet.getBottomCenter());
        player.baseTick();
        enable(player);
        t.assertTrue(CombatStep.attempt(player,CombatStep.UP) && !CombatStep.brake(player),"Duplicate click");
        t.runAfterDelay(2,()->{
            t.assertTrue(CombatStep.brake(player) && player.getDeltaMovement().length()<.12
                    && !CombatStep.brake(player) && !CombatStep.attempt(player,0)
                    && FootworkGameTest.strike(player,false),"Brake refreshed immunity or cooldown");
            t.assertTrue(CombatStep.stamina(player)==70,"Braking changed stamina");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void staminaBoundaries(GameTestHelper t) {
        int roll = Stamina.cost(CombatNetwork.ROLL);
        int water = Stamina.cost(CombatNetwork.WATER_DODGE);
        int air = Stamina.cost(CombatNetwork.AIR);
        t.assertTrue(roll==30 && water==30 && air==40,"Unexpected movement costs");
        var exact = new Stamina(30, 12).spend(roll, 12);
        t.assertTrue(exact != null && exact.available(32)==0 && exact.available(33)==1
                && exact.available(132)==100 && exact.available(5000000000L)==100,
                "Recovery delay, rate or cap");
        t.assertTrue(exact.spend(roll,61)==null && exact.spend(roll,62).points()==0
                && exact.spend(water,62).points()==0 && exact.spend(air,62)==null,
                "Thirty stamina should allow a roll or water dodge only");
        t.succeed();
    }

    @GameTest(template="kiln_test")
    public static void landingPreservesAirCooldown(GameTestHelper t) {
        var p = t.makeMockPlayer(GameType.SURVIVAL);
        var feet = t.absolutePos(new BlockPos(2,2,2));
        t.getLevel().setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        p.setPos(feet.getBottomCenter().add(0,.4,0));
        p.setOnGround(false);
        enable(p);
        t.assertTrue(CombatStep.attempt(p,CombatStep.RIGHT,PyrionCombat.AirMode.EVERYWHERE),"Air dodge");
        t.runAfterDelay(13,()->{
            p.setPos(feet.getBottomCenter());
            p.setOnGround(true);
            CombatStep.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
            t.assertTrue(!CombatStep.attempt(p,0) && CombatStep.stamina(p)==60,
                    "Landing shortened the air cooldown");
        });
        t.runAfterDelay(14,()->{
            t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==30,
                    "Landing should allow a roll after fourteen ticks");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void consecutiveWaterDodges(GameTestHelper t) {
        var p = t.makeMockPlayer(GameType.SURVIVAL);
        var feet = t.absolutePos(new BlockPos(2,2,2));
        t.getLevel().setBlockAndUpdate(feet,Blocks.WATER.defaultBlockState());
        p.setPos(feet.getBottomCenter());
        p.baseTick();
        enable(p);
        t.assertTrue(CombatStep.attempt(p,CombatStep.UP),"Water entry");
        t.runAfterDelay(8,()->t.assertTrue(CombatStep.brake(p)
                && !CombatStep.attempt(p,CombatStep.DOWN),"Late brake should preserve cooldown"));
        t.runAfterDelay(10,()->t.assertTrue(CombatStep.attempt(p,CombatStep.DOWN)
                && CombatStep.stamina(p)==40 && !FootworkGameTest.strike(p,false),
                "Second dodge did not start a fresh evade window"));
        t.runAfterDelay(15,()->t.assertTrue(FootworkGameTest.strike(p,false),
                "Chained water dodge protected the recovery gap"));
        t.runAfterDelay(20,()->t.assertTrue(CombatStep.attempt(p,CombatStep.LEFT)
                && CombatStep.stamina(p)==10,"Third water dodge"));
        t.runAfterDelay(30,()->t.assertTrue(!CombatStep.attempt(p,CombatStep.RIGHT)
                && CombatStep.stamina(p)==10,"Fourth dodge bypassed stamina"));
        t.runAfterDelay(59,()->t.assertTrue(!CombatStep.attempt(p,CombatStep.RIGHT)
                && CombatStep.stamina(p)==29,"Water stamina returned early"));
        t.runAfterDelay(60,()->{
            t.assertTrue(CombatStep.attempt(p,CombatStep.RIGHT) && CombatStep.stamina(p)==0,
                    "Water dodge should return at exactly thirty stamina");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void rollExhaustionAndRecovery(GameTestHelper t) {
        var p = t.makeMockPlayer(GameType.SURVIVAL);
        var feet = t.absolutePos(new BlockPos(2,2,2));
        t.getLevel().setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        p.setPos(feet.getBottomCenter());
        p.setOnGround(true);
        enable(p);
        float food = p.getFoodData().getExhaustionLevel();
        t.assertTrue(CombatStep.attempt(p,0) && !CombatStep.attempt(p,0)
                && CombatStep.stamina(p)==70 && p.getFoodData().getExhaustionLevel()==food,
                "First roll charged twice or charged food");
        t.runAfterDelay(12,()->t.assertTrue(CombatStep.attempt(p,0)
                && CombatStep.stamina(p)==40,"Second roll"));
        t.runAfterDelay(23,()->t.assertFalse(CombatStep.attempt(p,0),"Third roll too early"));
        t.runAfterDelay(24,()->t.assertTrue(CombatStep.attempt(p,0)
                && CombatStep.stamina(p)==10 && !FootworkGameTest.strike(p,false),
                "Full stamina should support three consecutive rolls"));
        t.runAfterDelay(36,()->{
            CombatStep.configure(p,0);
            enable(p);
            p.setDeltaMovement(0,0,0);
            t.assertTrue(!CombatStep.attempt(p,0) && CombatStep.stamina(p)==10
                    && p.getDeltaMovement().lengthSqr()==0 && FootworkGameTest.strike(p,false),
                    "Exhaustion granted movement, immunity or refunded stamina on toggle");
        });
        t.runAfterDelay(44,()->t.assertTrue(CombatStep.stamina(p)==10,"Early recovery"));
        t.runAfterDelay(63,()->t.assertTrue(!CombatStep.attempt(p,0)
                && CombatStep.stamina(p)==29,"Rolled below cost"));
        t.runAfterDelay(64,()->{
            t.assertTrue(CombatStep.attempt(p,0) && CombatStep.stamina(p)==0,
                    "Denied input reset cooldown or delayed recovery");
            t.succeed();
        });
    }

    @GameTest(template="kiln_test")
    public static void onePoolAcrossEnvironments(GameTestHelper t) {
        var p = t.makeMockPlayer(GameType.SURVIVAL);
        var feet = t.absolutePos(new BlockPos(2,2,2));
        var world = t.getLevel();
        world.setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        p.setPos(feet.getBottomCenter());
        p.setOnGround(true);
        enable(p);
        t.assertTrue(CombatStep.attempt(p,0),"Roll");
        t.runAfterDelay(26,()->{
            world.setBlockAndUpdate(feet,Blocks.WATER.defaultBlockState());
            world.setBlockAndUpdate(feet.above(),Blocks.WATER.defaultBlockState());
            p.baseTick();
            p.setOnGround(true);
            t.assertTrue(CombatStep.attempt(p,CombatStep.UP) && CombatStep.stamina(p)==46,
                    "Pool floor used a separate resource");
        });
        t.runAfterDelay(48,()->{
            // Drain the column so the jump fits below the test structure's ceiling.
            world.setBlockAndUpdate(feet.above(),Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(feet,Blocks.AIR.defaultBlockState());
            p.setPos(feet.getBottomCenter().add(0,.4,0));
            p.baseTick();
            p.setOnGround(false);
            t.assertTrue(CombatStep.actionFor(p)==CombatNetwork.AIR,"Test player still in water");
            t.assertTrue(CombatStep.stamina(p)==48,"Leaving the pool reset the resource");
            t.assertTrue(CombatStep.attempt(p,CombatStep.RIGHT,PyrionCombat.AirMode.EVERYWHERE),
                    "Air dodge rejected after water cooldown");
            t.assertTrue(CombatStep.stamina(p)==8,"Air dodge did not share water stamina");
            t.succeed();
        });
    }
}
