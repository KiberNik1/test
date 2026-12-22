package dev.ninefold.core;

/** The Mender's invulnerability meter, 0..100. */
public final class Surge {
    public static final int DURATION = 160;
    public float charge;
    public int active;

    public void heal(boolean targetWasHurt) {
        if (active == 0) charge = Math.min(100f, charge + (targetWasHurt ? 0.125f : 0.0625f));
    }
    public boolean activate() {
        if (charge < 100f || active > 0) return false;
        active = DURATION;
        return true;
    }
    public void tick() {
        if (active > 0) { active--; charge = 100f * active / DURATION; }
    }
}
