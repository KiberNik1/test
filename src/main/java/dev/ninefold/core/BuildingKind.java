package dev.ninefold.core;

public enum BuildingKind {
    TURRET("Turret", 130), SUPPLY("Supply Post", 100), WARP_IN("Warp Entrance", 50), WARP_OUT("Warp Exit", 50);
    public final String title;
    public final int cost;
    BuildingKind(String title, int cost) { this.title = title; this.cost = cost; }
    public static final int MAX_METAL = 200, UPGRADE_COST = 200;
    public static int maxHealth(int level) { return level >= 3 ? 216 : level == 2 ? 180 : 150; }
    public static int turretInterval(int level) { return level >= 3 ? 3 : level == 2 ? 3 : 6; }
    public static float turretDamage(int level) { return level >= 3 ? 18 : 14; }
    public static BuildingKind byId(int i) { return i >= 0 && i < values().length ? values()[i] : TURRET; }
}
