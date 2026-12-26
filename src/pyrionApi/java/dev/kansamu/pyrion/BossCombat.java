package dev.kansamu.pyrion;

import java.util.function.Consumer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;

/** Compile-only signatures of the optional API. Never registered, loaded or shipped. */
public final class BossCombat {
    public static boolean isTimingShield(ItemStack stack) { throw new AssertionError(); }
    public static boolean inLandChallenge(Player player) { throw new AssertionError(); }

    public static final class Duel {}

    public static final class Incoming extends Event {
        public Player player;
        public boolean blockable;
        public void evade() { throw new AssertionError(); }
    }

    public static final class Guard extends Event {
        public Player player;
        public Duel duel;
        public void extendSpacing(int ticks) { throw new AssertionError(); }
    }

    public static final class Melee extends Event {
        public Player player;
        public Duel duel;
        public boolean claim(float multiplier, Consumer<Boolean> result) { throw new AssertionError(); }
    }
}
