package dev.ninefold.client;

import dev.ninefold.Net;
import dev.ninefold.core.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

public final class Menus extends Screen {
    private record Option(String label, String hint, int op, int arg, ClassType icon) {}
    private final List<Option> options;

    private Menus(String title, List<Option> options) { super(Component.literal(title)); this.options = options; }

    private static void show(String title, List<Option> o) { Minecraft.getInstance().setScreen(new Menus(title, o)); }

    static void team() {
        show("Choose your team", List.of(
                new Option("Amber", "", Net.TEAM, Team.AMBER.ordinal(), null),
                new Option("Teal", "", Net.TEAM, Team.TEAL.ordinal(), null)));
    }

    static void loadout() {
        var list = new ArrayList<Option>();
        for (ClassType c : ClassType.values()) {
            String weapons = String.join(", ", c.loadout.stream().map(w -> w.title).toList());
            list.add(new Option(c.title, c.health + " HP, speed " + Math.round(c.speed * 100) + "%. " + c.ability + ". " + weapons,
                    Net.CLASS, c.ordinal(), c));
        }
        show("Loadout: choose a class", list);
    }

    /** 0 build, 1 demolish, 2 disguise. */
    public static void open(int which) {
        var list = new ArrayList<Option>();
        if (which == 2) {
            for (ClassType c : ClassType.values()) list.add(new Option(c.title, "Appear as an enemy " + c.title, Net.DISGUISE, c.ordinal(), c));
            list.add(new Option("Remove disguise", "", Net.DISGUISE, -1, null));
            show("Disguise", list);
        } else {
            for (BuildingKind k : BuildingKind.values())
                list.add(new Option(k.title + (which == 0 ? " (" + k.cost + ")" : ""), "",
                        which == 0 ? Net.BUILD : Net.DEMOLISH, k.ordinal(), null));
            show(which == 0 ? "Construct" : "Demolish", list);
        }
    }

    @Override protected void init() {
        for (int i = 0; i < options.size(); i++) {
            Option o = options.get(i);
            int x = width / 2 - 155 + (i % 2) * 160, y = 45 + (i / 2) * 24;
            var b = Button.builder(Component.literal(o.label), btn -> {
                Net.toServer(new Net.Cmd(o.op, o.arg));
                onClose();
            }).bounds(x + 24, y, 126, 20);
            if (!o.hint.isEmpty()) b.tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(o.hint)));
            addRenderableWidget(b.build());
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 24, 0xFFFFD27F);
        for (int i = 0; i < options.size(); i++) {
            ClassType c = options.get(i).icon;
            if (c != null) g.blit(Hud.icon(c), width / 2 - 154 + (i % 2) * 160, 45 + (i / 2) * 24, 0, 0, 20, 20, 20, 20);
        }
        super.render(g, mx, my, partial);
    }

    @Override public boolean isPauseScreen() { return false; }
}
