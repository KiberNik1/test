package dev.ninefold.client;

import dev.ninefold.NineFold;
import dev.ninefold.Net;
import dev.ninefold.WeaponItem;
import dev.ninefold.core.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NineFold.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}
    private static int lastSlot, currentSlot;
    private static boolean airJumpUsed, jumpWasDown, sentAttack, sentUse;
    private static float recoil;

    public static void impulse(Net.Impulse i) {
        var p = Minecraft.getInstance().player;
        if (p != null) p.setDeltaMovement(p.getDeltaMovement().add(i.x(), i.y(), i.z()));
    }

    @SubscribeEvent static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) { ClientData.STATES.clear(); ClientData.hud = null; ClientData.FEED.clear(); return; }
        ClassType cls = ClientData.myClass();
        if (e.phase == TickEvent.Phase.START) {
            while (ClientSetup.TEAM.consumeClick()) Menus.team();
            while (ClientSetup.LOADOUT.consumeClick()) Menus.loadout();
            if (cls == null) return;
            while (mc.options.keyDrop.consumeClick()) {} // Q must not drop weapons while in the arena
            int slot = p.getInventory().selected;
            while (ClientSetup.LAST.consumeClick()) slot = lastSlot;
            if (slot != currentSlot) { lastSlot = currentSlot; currentSlot = slot; }
            p.getInventory().selected = slot;
            return;
        }
        if (cls == null) return;
        boolean armed = p.getMainHandItem().getItem() instanceof WeaponItem && mc.screen == null;
        boolean attack = armed && mc.options.keyAttack.isDown();
        boolean use = armed && mc.options.keyUse.isDown();
        boolean reload = false;
        while (ClientSetup.RELOAD.consumeClick()) reload = true;
        if (attack != sentAttack || use != sentUse || reload) {
            Net.toServer(new Net.Input(attack, use, reload));
            sentAttack = attack;
            sentUse = use;
        }
        if (recoil > 0) recoil *= 0.6f;
        if (attack && p.tickCount % 4 == 0) recoil = 1;
        movement(mc, p, cls);
    }

    private static void movement(Minecraft mc, LocalPlayer p, ClassType cls) {
        boolean jump = mc.options.keyJump.isDown();
        if (p.onGround()) airJumpUsed = false;
        else if (!p.isInWater() && !p.getAbilities().flying && !p.onClimbable()) {
            Vec3 v = p.getDeltaMovement();
            double fwd = p.input.forwardImpulse, side = p.input.leftImpulse;
            double yaw = Math.toRadians(p.getYRot());
            double wx = -Math.sin(yaw) * fwd + Math.cos(yaw) * side;
            double wz = Math.cos(yaw) * fwd + Math.sin(yaw) * side;
            double[] a = Movement.airAccelerate(v.x, v.z, wx, wz, 0.09 * cls.speed, 0.035);
            double y = v.y;
            if (cls == ClassType.RUNNER && jump && !jumpWasDown && !airJumpUsed) {
                airJumpUsed = true;
                y = 0.46;
                double len = Math.hypot(wx, wz);
                if (len > 0.1) { // the second jump may change direction
                    double sp = Math.max(Math.hypot(a[0], a[1]), 0.28);
                    a[0] = wx / len * sp; a[1] = wz / len * sp;
                }
                Net.toServer(new Net.Cmd(Net.AIR_JUMP, 0));
            }
            p.setDeltaMovement(a[0], y, a[1]);
        }
        jumpWasDown = jump;
    }

    /** Mouse buttons drive the weapons, not vanilla block breaking and item use. */
    @SubscribeEvent static void click(InputEvent.InteractionKeyMappingTriggered e) {
        var p = Minecraft.getInstance().player;
        if (p != null && ClientData.myClass() != null && p.getMainHandItem().getItem() instanceof WeaponItem) {
            e.setSwingHand(false);
            e.setCanceled(true);
        }
    }

    /** First person animation: recoil, reload dip and rotary spin shake. */
    @SubscribeEvent static void hand(RenderHandEvent e) {
        if (!(e.getItemStack().getItem() instanceof WeaponItem w) || ClientData.myClass() == null) return;
        var pose = e.getPoseStack();
        var hud = ClientData.hud;
        if (hud != null && hud.scoped()) { e.setCanceled(true); return; }
        if (hud != null && hud.reloading()) {
            float wave = (float) Math.sin(System.currentTimeMillis() / 120.0);
            pose.translate(0, -0.18 + 0.03 * wave, 0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(14 + 4 * wave));
        } else if (w.type.kind != WeaponType.Kind.MELEE && w.type.kind != WeaponType.Kind.KNIFE) {
            pose.translate(0, 0, 0.08 * recoil);
            if (w.type == WeaponType.ROTARY && recoil > 0.05f)
                pose.translate(Math.sin(System.currentTimeMillis() / 15.0) * 0.008, 0, 0);
        }
    }

    @SubscribeEvent static void fov(ComputeFovModifierEvent e) {
        if (ClientData.hud != null && ClientData.hud.scoped()) e.setNewFovModifier(0.25f);
    }

    @SubscribeEvent static void hideVanilla(RenderGuiOverlayEvent.Pre e) {
        if (ClientData.myClass() == null) return;
        String path = e.getOverlay().id().getPath();
        if (path.equals("hotbar") || path.equals("player_health") || path.equals("food_level") || path.equals("armor_level")
                || path.equals("crosshair") || path.equals("experience_bar") || path.equals("item_name")) e.setCanceled(true);
    }

    @SubscribeEvent static void body(RenderPlayerEvent.Pre e) {
        var s = ClientData.STATES.get(e.getEntity().getUUID());
        if (s != null && s.cloaked() && e.getEntity() != Minecraft.getInstance().player
                && ClientData.myTeam().enemyOf(Team.byId(s.team()))) e.setCanceled(true);
    }

    @SubscribeEvent static void nameTag(RenderNameTagEvent e) {
        var s = ClientData.STATES.get(e.getEntity().getUUID());
        if (s != null && ClientData.myTeam().enemyOf(Team.byId(s.team()))) e.setResult(Event.Result.DENY);
    }
}
