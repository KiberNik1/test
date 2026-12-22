package dev.ninefold.client;

import dev.ninefold.ArenaBuilding;
import dev.ninefold.NineFold;
import dev.ninefold.WeaponItem;
import dev.ninefold.core.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.client.gui.overlay.ForgeGui;

public final class Hud {
    private Hud() {}

    static ResourceLocation icon(ClassType c) { return new ResourceLocation(NineFold.ID, "textures/gui/class_" + c.id() + ".png"); }

    private static void bar(GuiGraphics g, int x, int y, int w, int percent, int color, String label) {
        g.fill(x - 1, y - 1, x + w + 1, y + 9, 0xA0000000);
        g.fill(x, y, x + w * Math.max(0, Math.min(100, percent)) / 100, y + 8, color);
        g.drawString(Minecraft.getInstance().font, label, x + 3, y, 0xFFFFFFFF);
    }

    static void render(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        ClassType cls = ClientData.myClass();
        if (p == null || cls == null || mc.options.hideGui) return;
        var font = mc.font;
        Team team = ClientData.myTeam();
        var hud = ClientData.hud;
        int teamColor = 0xFF000000 | team.color;

        // health, class icon and team
        g.fill(8, h - 44, 112, h - 8, 0xB0181818);
        g.fill(8, h - 44, 112, h - 41, teamColor);
        g.blit(icon(cls), 12, h - 38, 0, 0, 24, 24, 24, 24);
        int hp = (int) Math.ceil(p.getHealth());
        g.pose().pushPose();
        g.pose().translate(42, h - 37, 0);
        g.pose().scale(2, 2, 1);
        g.drawString(font, String.valueOf(hp), 0, 0, hp < cls.health / 3 ? 0xFFFF4040 : 0xFFFFFFFF);
        g.pose().popPose();
        g.drawString(font, team.title + " " + cls.title, 42, h - 19, teamColor);

        // weapon and ammunition
        g.fill(w - 130, h - 44, w - 8, h - 8, 0xB0181818);
        g.fill(w - 130, h - 44, w - 8, h - 41, teamColor);
        if (p.getMainHandItem().getItem() instanceof WeaponItem item) {
            g.renderItem(p.getMainHandItem(), w - 30, h - 34);
            g.drawString(font, item.type.title, w - 124, h - 37, 0xFFFFFFFF);
            if (hud != null && hud.clip() >= 0) {
                String ammo = hud.reloading() ? "reloading" : hud.clip() + (hud.reserve() >= 0 ? " / " + hud.reserve() : "");
                g.drawString(font, ammo, w - 124, h - 22, 0xFFFFD27F);
            }
        }
        // weapon slots
        int n = cls.loadout.size(), x0 = w / 2 - n * 11;
        for (int i = 0; i < n; i++) {
            int x = x0 + i * 22;
            g.fill(x, h - 28, x + 20, h - 8, i == p.getInventory().selected ? teamColor : 0x90181818);
            g.renderItem(p.getInventory().getItem(i), x + 2, h - 26);
            g.drawString(font, String.valueOf(i + 1), x + 1, h - 37, 0xFFCCCCCC);
        }

        if (hud != null) {
            if (hud.scoped()) {
                int side = (w - h) / 2;
                g.fill(0, 0, side, h, 0xF0000000);
                g.fill(w - side, 0, w, h, 0xF0000000);
                bar(g, w / 2 + 20, h / 2 + 12, 60, hud.charge(), 0xFFD04040, hud.charge() + "%");
            }
            if (hud.surge() >= 0) bar(g, w / 2 - 60, h - 54, 120, hud.surge(), teamColor,
                    hud.surge() >= 100 ? "SURGE READY" : "Surge " + hud.surge() + "%");
            if (hud.cloak() >= 0) bar(g, w - 130, h - 56, 122, hud.cloak(), 0xFF7070C0, "Veil");
            if (hud.metal() >= 0) {
                bar(g, w - 130, h - 56, 122, hud.metal() / 2, 0xFF808890, "Metal " + hud.metal());
                int y = 8;
                for (String line : hud.buildings().split("\n")) {
                    if (line.isEmpty()) continue;
                    g.fill(6, y - 2, 12 + font.width(line), y + 10, 0xA0000000);
                    g.drawString(font, line, 9, y, 0xFFFFFFFF);
                    y += 13;
                }
            }
        }
        // crosshair
        int cx = w / 2, cy = h / 2;
        g.fill(cx - 5, cy, cx - 1, cy + 1, 0xFFFFFFFF);
        g.fill(cx + 2, cy, cx + 6, cy + 1, 0xFFFFFFFF);
        g.fill(cx, cy - 5, cx + 1, cy - 1, 0xFFFFFFFF);
        g.fill(cx, cy + 2, cx + 1, cy + 6, 0xFFFFFFFF);

        // friend or foe label for whatever is under the crosshair
        if (mc.hitResult instanceof EntityHitResult hit) {
            Team other = Team.NONE;
            boolean hide = false;
            if (hit.getEntity() instanceof ArenaBuilding b) other = b.team();
            else if (hit.getEntity() instanceof Player o) {
                var s = ClientData.STATES.get(o.getUUID());
                if (s != null) {
                    other = Team.byId(s.team());
                    // a disguised or veiled enemy gives nothing away
                    hide = team.enemyOf(other) && (s.cloaked() || s.disguise() >= 0);
                }
            }
            if (other != Team.NONE && !hide)
                g.drawCenteredString(font, team.enemyOf(other) ? "ENEMY" : "FRIEND", cx, cy + 10, 0xFF000000 | other.color);
        }

        // kill feed
        long now = System.currentTimeMillis();
        ClientData.FEED.removeIf(f -> f.expires() < now);
        int y = 8;
        for (var f : ClientData.FEED) {
            var k = f.kill();
            String mid = k.weapon().isEmpty() ? " fell: " : " [" + k.weapon() + "] ";
            int x = w - 10 - font.width(k.killer() + mid + k.victim());
            g.fill(x - 3, y - 2, w - 7, y + 10, 0xA0000000);
            x = g.drawString(font, k.killer(), x, y, 0xFF000000 | Team.byId(k.killerTeam()).color);
            x = g.drawString(font, mid, x, y, 0xFFDDDDDD);
            g.drawString(font, k.victim(), x, y, 0xFF000000 | Team.byId(k.victimTeam()).color);
            y += 13;
        }
    }
}
