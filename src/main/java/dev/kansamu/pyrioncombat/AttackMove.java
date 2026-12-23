package dev.kansamu.pyrioncombat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.world.item.ItemStack;

/** Times relative to server confirmation. The same contact frame drives both cameras and damage. */
enum AttackMove {
    NONE(null,0,0,0,0),
    SLASH(Weapon.SWORD,0,2,6,1),
    RISE(Weapon.SWORD,0,2,6,1),
    CUT(Weapon.SWORD,0,3,7,1),
    RETREAT(Weapon.SWORD,14,3,5,.9f),
    THRUST(Weapon.SWORD,22,4,9,1.25f),
    HACK(Weapon.AXE,0,3,8,1),
    BACKSWING(Weapon.AXE,0,3,8,1),
    RAISE(Weapon.AXE,0,8,8,0),
    SWEEP(Weapon.AXE,20,5,11,1),
    CHOP(Weapon.AXE,36,4,14,1.55f),
    JAB(Weapon.SPEAR,0,2,6,1),
    LUNGE(Weapon.SPEAR,0,2,7,1),
    RETURN(Weapon.SPEAR,16,4,7,1),
    CHASE(Weapon.SPEAR,20,3,6,1.2f),
    DIVE(Weapon.SPEAR,0,9,18,0);

    enum Weapon { SWORD, AXE, SPEAR }
    final Weapon weapon;
    final int cost, hit, duration;
    final float power;
    AttackMove(Weapon weapon, int cost, int hit, int duration, float power) {
        this.weapon=weapon;
        this.cost=cost;
        this.hit=hit;
        this.duration=duration;
        this.power=power;
    }

    private static final TagKey<Item> EXCLUDED = tag("excluded");
    private static final TagKey<Item> SWORDS = tag("swords");
    private static final TagKey<Item> AXES = tag("axes");
    private static final TagKey<Item> SPEARS = tag("spears");

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(PyrionCombat.ID, path));
    }

    // Resolve live tags on both sides. A pack can override or opt out without replacing a weapon.
    static Weapon weapon(ItemStack stack) {
        if (stack.isEmpty() || stack.is(EXCLUDED)) return null;
        if (stack.is(SPEARS)) return Weapon.SPEAR;
        if (stack.is(AXES)) return Weapon.AXE;
        if (stack.is(SWORDS)) return Weapon.SWORD;
        Weapon special = PyrionCompat.weapon(stack);
        if (special != null) return special;
        if (stack.is(Tags.Items.TOOLS_SPEAR)) return Weapon.SPEAR;
        if (stack.is(ItemTags.AXES)) return Weapon.AXE;
        if (stack.is(ItemTags.SWORDS)) return Weapon.SWORD;
        if (stack.getItem() instanceof TridentItem) return Weapon.SPEAR;
        if (stack.getItem() instanceof AxeItem) return Weapon.AXE;
        return stack.getItem() instanceof SwordItem ? Weapon.SWORD : null;
    }

    AttackMove nextBasic() {
        return switch (this) {
            case SLASH -> RISE;
            case RISE -> CUT;
            case HACK -> BACKSWING;
            case JAB -> LUNGE;
            default -> NONE;
        };
    }

    AttackMove branch() {
        return switch (this) {
            case SLASH -> RETREAT;
            case RISE -> THRUST;
            case HACK, BACKSWING -> SWEEP;
            case JAB, LUNGE -> RETURN;
            case DIVE -> CHASE;
            case RAISE -> CHOP;
            default -> NONE;
        };
    }
}
