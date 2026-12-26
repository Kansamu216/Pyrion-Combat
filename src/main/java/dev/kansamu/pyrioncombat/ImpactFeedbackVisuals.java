package dev.kansamu.pyrioncombat;

/** Deterministic client feedback timing shared by first and third person views. */
final class ImpactFeedbackVisuals {
    static final int HIT_TICKS = 4;
    static final int MISS_TICKS = 2;

    private ImpactFeedbackVisuals() {}

    static int duration(boolean landed) {
        return landed ? HIT_TICKS : MISS_TICKS;
    }

    static float pulse(boolean landed, float age) {
        int duration = duration(landed);
        if (age < 0 || age >= duration) return 0;
        float progress = (age + 1) / duration;
        return (float)Math.sin(Math.PI * progress);
    }

    static float handRecoil(boolean landed, float age) {
        return (landed ? .14f : .045f) * pulse(landed, age);
    }

    static float modelRecoil(boolean landed, float age) {
        return (landed ? .24f : .075f) * pulse(landed, age);
    }

    static int particleCount(boolean landed) {
        return landed ? 6 : 2;
    }

    static float soundVolume(boolean landed) {
        return landed ? .7f : .35f;
    }

    static float soundPitch(boolean landed) {
        return landed ? 1.05f : .82f;
    }

    static boolean clientSoundAllowed(boolean landed, String feedbackId) {
        return landed && feedbackId != null && !feedbackId.endsWith(":sweep_contact");
    }

    static boolean firstPersonAttackAllowed(boolean attackVisible, boolean firstPersonEnabled,
            boolean weaponMatch, boolean timingShield) {
        return attackVisible && firstPersonEnabled && weaponMatch && !timingShield;
    }

    static boolean thirdPersonImpactAllowed(boolean attackPoseEnabled, boolean dodgeActive) {
        return attackPoseEnabled && !dodgeActive;
    }
}
