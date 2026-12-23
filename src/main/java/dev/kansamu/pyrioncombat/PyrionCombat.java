package dev.kansamu.pyrioncombat;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

@Mod(PyrionCombat.ID)
public final class PyrionCombat {
    public static final String ID = "pyrion_combat";
    static final int STEP = 1, COUNTER = 2, AIR = 4, ATTACK = 8, ALL = STEP | COUNTER | AIR | ATTACK;
    enum AirMode { DISABLED, CHALLENGE, EVERYWHERE }

    private static final ModConfigSpec.Builder RULES = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue STEPS = RULES.define("allowDodge", true);
    static final ModConfigSpec.BooleanValue MOB_EVASION = RULES
            .comment("Evade direct hostile mob melee during the first five ticks. Boss rules are separate.")
            .define("evadeMobMelee", true);
    private static final ModConfigSpec.BooleanValue ATTACKS = RULES.define("allowWeaponTechniques", true);
    private static final ModConfigSpec.BooleanValue COUNTERS = RULES.define("allowDuetCounter", true);
    static final ModConfigSpec.EnumValue<AirMode> AIR_MODE = RULES
            .comment("CHALLENGE permits one air dodge per jump in active stag and forge arenas.")
            .defineEnum("airDodge", AirMode.CHALLENGE);
    private static final ModConfigSpec RULE_SPEC = RULES.build();

    private static final ModConfigSpec.Builder OPTIONS = new ModConfigSpec.Builder();
    static final ModConfigSpec.BooleanValue ENABLED = OPTIONS.define("enabled", true);
    static final ModConfigSpec.BooleanValue INPUT = OPTIONS.define("dodge", true);
    static final ModConfigSpec.BooleanValue ATTACK_INPUT = OPTIONS.define("weaponTechniques", true);
    static final ModConfigSpec.BooleanValue FIRST_PERSON = OPTIONS.define("firstPersonTechniques", true);
    static final ModConfigSpec.BooleanValue ATTACK_POSE = OPTIONS.define("thirdPersonTechniques", true);
    static final ModConfigSpec.BooleanValue PARRY = OPTIONS.define("duetCounter", true);
    static final ModConfigSpec.BooleanValue AIR_INPUT = OPTIONS.define("airDodge", true);
    static final ModConfigSpec.BooleanValue HUD = OPTIONS.define("showTiming", true);
    static final ModConfigSpec.BooleanValue STAMINA_HUD = OPTIONS.define("showStamina", true);
    static final ModConfigSpec.BooleanValue ROLL = OPTIONS.define("thirdPersonRoll", true);
    static final ModConfigSpec.BooleanValue WATER_POSE = OPTIONS.define("thirdPersonWaterDodge", true);
    private static final ModConfigSpec CLIENT_SPEC = OPTIONS.build();

    public PyrionCombat(ModContainer container) {
        PyrionCompat.init();
        container.registerConfig(ModConfig.Type.COMMON, RULE_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
    }

    static int allowed() {
        int movement = STEPS.get() ? STEP | (AIR_MODE.get() == AirMode.DISABLED ? 0 : AIR) : 0;
        return movement | (PyrionCompat.LOADED && COUNTERS.get() ? COUNTER : 0) | (ATTACKS.get() ? ATTACK : 0);
    }

    static int preferences() {
        if (!ENABLED.get()) return 0;
        int movement = INPUT.get() ? STEP | (AIR_INPUT.get() ? AIR : 0) : 0;
        return movement | (PyrionCompat.LOADED && PARRY.get() ? COUNTER : 0) | (ATTACK_INPUT.get() ? ATTACK : 0);
    }
}
