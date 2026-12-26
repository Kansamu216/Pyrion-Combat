package dev.kansamu.pyrioncombat;

/** Deterministic timing curves shared by the client presentation and tests. */
final class GuardFeedbackVisuals {
    static final int SUCCESS_TICKS = 7;
    static final int RIPOSTE_TICKS = 8;
    static final int FAILURE_TICKS = 4;

    private GuardFeedbackVisuals() {}

    static int duration(GuardResult result) {
        return switch (result) {
            case SUCCESS -> SUCCESS_TICKS;
            case RIPOSTE -> RIPOSTE_TICKS;
            case FAILURE -> FAILURE_TICKS;
            default -> 0;
        };
    }

    static float pulse(GuardResult result, float age) {
        int duration = duration(result);
        if (duration == 0 || age < 0 || age >= duration) return 0;
        float u = Math.clamp(age / duration, 0, 1);
        return (float) Math.sin(Math.PI * u);
    }

    static float cameraRoll(GuardResult result, float age) {
        float pulse = pulse(result, age);
        return switch (result) {
            case SUCCESS -> 4.5f * pulse;
            case RIPOSTE -> -3.5f * pulse;
            case FAILURE -> 1.5f * pulse;
            default -> 0;
        };
    }

    static float cameraPitch(GuardResult result, float age) {
        float pulse = pulse(result, age);
        return switch (result) {
            case SUCCESS -> -1.25f * pulse;
            case RIPOSTE -> 1.0f * pulse;
            case FAILURE -> .5f * pulse;
            default -> 0;
        };
    }

    static float guardArmWeight(GuardResult result, float age) {
        float pulse = pulse(result, age);
        return switch (result) {
            case SUCCESS -> pulse;
            case RIPOSTE -> .85f * pulse;
            case FAILURE -> .55f * pulse;
            default -> 0;
        };
    }

    static boolean firstPersonRenderable(GuardResult result, float age, boolean matchingHand,
            boolean timingShield) {
        return matchingHand && timingShield && guardArmWeight(result, age) > 0;
    }
}
