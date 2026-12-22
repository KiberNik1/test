package dev.ninefold.core;

import static dev.ninefold.core.WeaponType.*;
import java.util.List;

public enum ClassType {
    RUNNER     ("Runner",     125, 1.33f, List.of(SPLITTER, SIDEARM, DRIFTWOOD), "Jump again in mid-air"),
    BOMBARDIER ("Bombardier", 200, 0.80f, List.of(SKYTUBE, PUMPGUN, SPADE), "Blast jumps with the tube"),
    TORCH      ("Torch",      175, 1.00f, List.of(KILN, PUMPGUN, HEARTH_AXE), "Alt fire: air blast"),
    BLASTER    ("Blaster",    175, 0.93f, List.of(LOBBER, TACKER, FLASK), "Alt fire: set off charges"),
    BULWARK    ("Bulwark",    300, 0.77f, List.of(ROTARY, PUMPGUN, KNUCKLES), "Alt fire: spin up"),
    BUILDER    ("Builder",    125, 1.00f, List.of(PUMPGUN, SIDEARM, SPANNER, BUILD_TABLET, SCRAP_TABLET), "Turret, supply post, warp pads"),
    MENDER     ("Mender",     150, 1.07f, List.of(DARTER, LIFELINE, SURGICAL_SAW), "Heal; alt fire: Surge"),
    MARKSMAN   ("Marksman",   125, 1.00f, List.of(LONGBARREL, BUZZ_SMG, MACHETE), "Alt fire: scope; headshots"),
    SHADE      ("Shade",      125, 1.07f, List.of(SIXSHOOTER, JAMMER, STILETTO, MASK_KIT, VEIL_WATCH), "Disguise, veil, backstab");

    public final String title, ability;
    public final int health;
    public final float speed;
    public final List<WeaponType> loadout;

    ClassType(String title, int health, float speed, List<WeaponType> loadout, String ability) {
        this.title = title; this.health = health; this.speed = speed; this.loadout = loadout; this.ability = ability;
    }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public static ClassType byId(int i) { return i >= 0 && i < values().length ? values()[i] : null; }
}
