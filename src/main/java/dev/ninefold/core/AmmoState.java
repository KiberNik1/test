package dev.ninefold.core;

/** Magazine, reserve, fire cooldown and reload timer of one weapon. */
public final class AmmoState {
    public final WeaponType type;
    public int clip, reserve, cooldown, reloading;

    public AmmoState(WeaponType type) { this.type = type; refill(); }

    public void refill() { clip = type.clip; reserve = type.reserve; reloading = 0; }

    public boolean usesAmmo() { return type.clip > 0 || type.reserve > 0; }

    public boolean canFire() {
        if (cooldown > 0) return false;
        if (!usesAmmo()) return true;
        if (type.clip == 0) return reserve > 0;
        // single-round reloads may be interrupted by firing
        return clip > 0 && (reloading == 0 || type.singleReload);
    }

    public boolean fire() {
        if (!canFire()) return false;
        if (type.clip > 0) clip--; else if (type.reserve > 0) reserve--;
        cooldown = type.interval;
        reloading = 0;
        return true;
    }

    public boolean startReload() {
        if (type.clip == 0 || reloading > 0 || clip >= type.clip || reserve <= 0) return false;
        reloading = type.reload;
        return true;
    }

    public void tick() {
        if (cooldown > 0) cooldown--;
        if (reloading > 0 && --reloading == 0) {
            int n = type.singleReload ? 1 : type.clip - clip;
            n = Math.min(n, reserve);
            clip += n; reserve -= n;
            if (type.singleReload && clip < type.clip && reserve > 0) reloading = type.reload;
        }
    }

    public void resupply(float fraction) {
        reserve = Math.min(type.reserve, reserve + (int) Math.ceil(type.reserve * fraction));
    }
}
