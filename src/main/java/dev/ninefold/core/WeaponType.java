package dev.ninefold.core;

/** Weapon statistics. Times are in ticks (20 per second). clip 0 = no magazine. */
public enum WeaponType {
    //            title              kind              dmg pel spread interval clip reserve reload single range
    SPLITTER     ("Splitter",        Kind.HITSCAN,      6, 10, 0.070f, 12,  6,  32, 10, true,  40),
    SIDEARM      ("Sidearm",         Kind.HITSCAN,     15,  1, 0.020f,  3, 12,  36, 22, false, 64),
    DRIFTWOOD    ("Driftwood Club",  Kind.MELEE,       35,  1, 0,      10,  0,   0,  0, false, 3.2f),
    SKYTUBE      ("Skyfire Tube",    Kind.ROCKET,      90,  1, 0,      16,  4,  20, 18, true,  96),
    PUMPGUN      ("Pump Gun",        Kind.HITSCAN,      6, 10, 0.060f, 13,  6,  32, 10, true,  40),
    SPADE        ("Trench Spade",    Kind.MELEE,       65,  1, 0,      16,  0,   0,  0, false, 3.2f),
    KILN         ("Kiln Thrower",    Kind.FLAME,        7,  1, 0,       2,  0, 200,  0, false, 7),
    HEARTH_AXE   ("Hearth Axe",      Kind.MELEE,       65,  1, 0,      16,  0,   0,  0, false, 3.2f),
    LOBBER       ("Lobber",          Kind.GRENADE,    100,  1, 0,      12,  4,  16, 12, true,  64),
    TACKER       ("Tack Charger",    Kind.STICKY,     120,  1, 0,      12,  8,  24, 14, true,  64),
    FLASK        ("Glass Flask",     Kind.MELEE,       65,  1, 0,      16,  0,   0,  0, false, 3.2f),
    ROTARY       ("Rotary Cannon",   Kind.HITSCAN,      9,  4, 0.080f,  2,  0, 200,  0, false, 48),
    KNUCKLES     ("Knuckles",        Kind.MELEE,       65,  1, 0,      16,  0,   0,  0, false, 3.0f),
    SPANNER      ("Spanner",         Kind.MELEE,       65,  1, 0,      16,  0,   0,  0, false, 3.2f),
    BUILD_TABLET ("Build Tablet",    Kind.BUILD,        0,  0, 0,      10,  0,   0,  0, false, 0),
    SCRAP_TABLET ("Scrap Tablet",    Kind.DEMOLISH,     0,  0, 0,      10,  0,   0,  0, false, 0),
    DARTER       ("Dart Rifle",      Kind.DART,        10,  1, 0,       6, 40, 150, 26, false, 64),
    LIFELINE     ("Lifeline Beam",   Kind.BEAM,         0,  0, 0,       1,  0,   0,  0, false, 9),
    SURGICAL_SAW ("Surgical Saw",    Kind.MELEE,       65,  1, 0,      16,  0,   0,  0, false, 3.2f),
    LONGBARREL   ("Longbarrel",      Kind.SNIPE,       50,  1, 0,      30,  0,  25,  0, false, 160),
    BUZZ_SMG     ("Buzz SMG",        Kind.HITSCAN,      8,  1, 0.030f,  2, 25,  75, 22, false, 48),
    MACHETE      ("Machete",         Kind.MELEE,       65,  1, 0,      16,  0,   0,  0, false, 3.2f),
    SIXSHOOTER   ("Six-Shooter",     Kind.HITSCAN,     40,  1, 0.015f, 10,  6,  24, 23, false, 64),
    JAMMER       ("Jammer",          Kind.SAP,          0,  0, 0,      20,  0,   0,  0, false, 3.5f),
    STILETTO     ("Stiletto",        Kind.KNIFE,       40,  1, 0,      16,  0,   0,  0, false, 3.0f),
    MASK_KIT     ("Mask Kit",        Kind.DISGUISE,     0,  0, 0,      10,  0,   0,  0, false, 0),
    VEIL_WATCH   ("Veil Watch",      Kind.CLOAK,        0,  0, 0,      20,  0,   0,  0, false, 0);

    public enum Kind { HITSCAN, MELEE, ROCKET, GRENADE, STICKY, FLAME, BUILD, DEMOLISH, DART, BEAM, SNIPE, SAP, KNIFE, DISGUISE, CLOAK }

    public final String title;
    public final Kind kind;
    public final int damage, pellets, interval, clip, reserve, reload;
    public final float spread, range;
    public final boolean singleReload;

    WeaponType(String title, Kind kind, int damage, int pellets, float spread, int interval,
               int clip, int reserve, int reload, boolean singleReload, float range) {
        this.title = title; this.kind = kind; this.damage = damage; this.pellets = pellets;
        this.spread = spread; this.interval = interval; this.clip = clip; this.reserve = reserve;
        this.reload = reload; this.singleReload = singleReload; this.range = range;
    }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
}
