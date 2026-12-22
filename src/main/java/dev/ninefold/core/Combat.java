package dev.ninefold.core;

public final class Combat {
    private Combat() {}

    public static final float BACKSTAB_DAMAGE = 1000f;

    /** Attacker stands behind: attacker-to-victim direction agrees with where the victim faces (horizontal). */
    public static boolean isBackstab(double lookX, double lookZ, double toVictimX, double toVictimZ) {
        double a = Math.hypot(lookX, lookZ), b = Math.hypot(toVictimX, toVictimZ);
        if (a < 1e-6 || b < 1e-6) return false;
        return (lookX * toVictimX + lookZ * toVictimZ) / (a * b) > 0.35;
    }

    /** True if the hit height is within the top part of the hitbox. */
    public static boolean isHeadshot(double hitY, double feetY, double height) {
        return hitY >= feetY + height * 0.78;
    }

    /** Charge 0..1 over 3.3 s; body 50..150, head triples while scoped. */
    public static float sniperDamage(int chargeTicks, boolean scoped, boolean head) {
        float charge = scoped ? Math.min(1f, chargeTicks / 66f) : 0f;
        float dmg = 50f + 100f * charge;
        return head && scoped ? dmg * 3f : dmg;
    }

    /** Damage falls from 100% at the centre to 50% at the edge of the blast. */
    public static float splash(float base, double distance, double radius) {
        if (distance >= radius) return 0f;
        return (float) (base * (1.0 - 0.5 * Math.max(0, distance) / radius));
    }

    public static float critChance(int recentDamage) {
        return Math.min(0.12f, 0.02f + recentDamage / 8000f);
    }

    public static float falloff(float dmg, double distance, double range) {
        double t = Math.max(0, Math.min(1, distance / range));
        return (float) (dmg * (1.25 - 0.75 * t));
    }
}
