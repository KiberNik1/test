package dev.ninefold.client;

import dev.ninefold.Net;
import dev.ninefold.core.*;
import net.minecraft.client.Minecraft;
import java.util.*;

public final class ClientData {
    private ClientData() {}
    public static final Map<UUID, Net.State> STATES = new HashMap<>();
    public static Net.Hud hud;
    record Feed(Net.Kill kill, long expires) {}
    static final Deque<Feed> FEED = new ArrayDeque<>();

    public static void state(Net.State s) { STATES.put(s.player(), s); }
    public static void kill(Net.Kill k) {
        FEED.addFirst(new Feed(k, System.currentTimeMillis() + 6000));
        while (FEED.size() > 5) FEED.removeLast();
    }
    static Net.State me() {
        var p = Minecraft.getInstance().player;
        return p == null ? null : STATES.get(p.getUUID());
    }
    static ClassType myClass() { var s = me(); return s == null ? null : ClassType.byId(s.cls()); }
    static Team myTeam() { var s = me(); return s == null ? Team.NONE : Team.byId(s.team()); }
}
