package dev.kansamu.pyrioncombat;

import dev.kansamu.pyrion.BossCombat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

/** The nested hooks are never resolved in an installation without Wandering Woods. */
final class PyrionCompat {
    private static final String ID = "pyrion";
    static final boolean LOADED = ModList.get().isLoaded(ID);
    private static final ResourceLocation MARLIN = ResourceLocation.fromNamespaceAndPath(ID, "sunfin_marlin");

    static void init() {
        if (LOADED) Hooks.register();
    }

    static boolean inLandChallenge(Player player) {
        return LOADED && Hooks.inLandChallenge(player);
    }

    static boolean isTimingShield(ItemStack shield) {
        return LOADED && Hooks.isTimingShield(shield);
    }

    // Arena hazards can use the same vanilla damage type as a regular melee swing.
    static boolean ownsDamage(Entity attacker) {
        return LOADED && ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType()).getNamespace());
    }

    static boolean sharedHealth(Entity first, Entity second) {
        return LOADED && first.getType() == second.getType()
                && MARLIN.equals(BuiltInRegistries.ENTITY_TYPE.getKey(first.getType()));
    }

    static AttackMove.Weapon weapon(ItemStack stack) {
        if (!LOADED) return null;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!ID.equals(id.getNamespace())) return null;
        return switch (id.getPath()) {
            case "pyrion_steel_sword", "driven_sword" -> AttackMove.Weapon.SWORD;
            case "pyrion_steel_axe", "driven_axe" -> AttackMove.Weapon.AXE;
            case "pyrion_steel_spear", "driven_spear" -> AttackMove.Weapon.SPEAR;
            default -> null;
        };
    }

    // Register explicitly. Automatic subscriber discovery would inspect the optional event types.
    private static final class Hooks {
        static void register() {
            NeoForge.EVENT_BUS.addListener(Hooks::incoming);
            NeoForge.EVENT_BUS.addListener(Hooks::guarded);
            NeoForge.EVENT_BUS.addListener(Hooks::melee);
        }

        static boolean inLandChallenge(Player player) { return BossCombat.inLandChallenge(player); }
        static boolean isTimingShield(ItemStack stack) { return BossCombat.isTimingShield(stack); }

        static void incoming(BossCombat.Incoming event) {
            // The encounter decides whether the contact is a pulse or sustained damage.
            // Older versions also enforce blockability in Incoming.evade().
            if (CombatStep.evading(event.player)) event.evade();
        }

        static void guarded(BossCombat.Guard event) {
            if (CombatStep.guarded(event.player, event.duel)) event.extendSpacing(10);
        }

        static void melee(BossCombat.Melee event) {
            CombatStep.melee(event.player, event.duel, event::claim);
        }
    }
}
