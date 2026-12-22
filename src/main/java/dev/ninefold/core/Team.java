package dev.ninefold.core;

public enum Team {
    NONE("-", 0xAAAAAA), AMBER("Amber", 0xE8962E), TEAL("Teal", 0x1FA7A0);
    public final String title;
    public final int color;
    Team(String title, int color) { this.title = title; this.color = color; }
    public boolean enemyOf(Team o) { return this != NONE && o != NONE && this != o; }
    public Team opposite() { return this == AMBER ? TEAL : this == TEAL ? AMBER : NONE; }
    public static Team byId(int i) { return i >= 0 && i < values().length ? values()[i] : NONE; }
}
