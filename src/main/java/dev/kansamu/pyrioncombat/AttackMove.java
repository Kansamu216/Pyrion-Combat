package dev.kansamu.pyrioncombat;

import net.minecraft.core.registries.BuiltInRegistries;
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

    static Weapon weapon(ItemStack stack) {
        if (stack.isEmpty()) return null;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals(PyrionCombat.CORE_NAMESPACE)) return null;
        return switch (id.getPath()) {
            case "pyrion_steel_sword", "driven_sword" -> Weapon.SWORD;
            case "pyrion_steel_axe", "driven_axe" -> Weapon.AXE;
            case "pyrion_steel_spear", "driven_spear" -> Weapon.SPEAR;
            default -> null;
        };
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
