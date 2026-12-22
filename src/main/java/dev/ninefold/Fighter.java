package dev.ninefold;

import dev.ninefold.core.*;
import java.util.*;

/** Server-side state of one enrolled player. */
public class Fighter {
    public Team team = Team.NONE;
    public ClassType cls;
    public ClassType disguise;
    public final Map<WeaponType, AmmoState> ammo = new EnumMap<>(WeaponType.class);
    public final Surge surge = new Surge();
    public int metal = BuildingKind.MAX_METAL;
    public boolean cloaked, scoped, attack, use, usePressed;
    public float cloakMeter = 100;
    public int spin, charge, recentDamage, blastJumpTicks, airblastCooldown, flameTicks;
    public final List<ArenaShot> stickies = new ArrayList<>();
    public java.util.UUID beamTarget;

    public void reset(ClassType c) {
        cls = c;
        ammo.clear();
        for (WeaponType w : c.loadout) ammo.put(w, new AmmoState(w));
        metal = BuildingKind.MAX_METAL;
        disguise = null;
        cloaked = scoped = attack = use = usePressed = false;
        cloakMeter = 100;
        spin = charge = airblastCooldown = 0;
        surge.charge = 0; surge.active = 0;
        stickies.forEach(s -> s.discard());
        stickies.clear();
        beamTarget = null;
    }
}
