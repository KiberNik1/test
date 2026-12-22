package dev.ninefold;

import dev.ninefold.core.*;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ServerEvents {
    @SubscribeEvent public void commands(RegisterCommandsEvent e) {
        var root = Commands.literal("ninefold");
        root.then(Commands.literal("leave").executes(c -> { Arena.leave(c.getSource().getPlayerOrException()); return 1; }));
        for (Team t : new Team[]{Team.AMBER, Team.TEAL})
            root.then(Commands.literal("team").then(Commands.literal(t.name().toLowerCase())
                    .executes(c -> { Arena.chooseTeam(c.getSource().getPlayerOrException(), t); return 1; })));
        for (ClassType k : ClassType.values())
            root.then(Commands.literal("class").then(Commands.literal(k.id())
                    .executes(c -> { Arena.chooseClass(c.getSource().getPlayerOrException(), k); return 1; })));
        e.getDispatcher().register(root);
    }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !Arena.enrolled(p) || !p.isAlive()) return;
        Fighter f = Arena.get(p);
        p.getFoodData().setFoodLevel(20);
        if (p.tickCount % 20 == 0) { Arena.giveKit(p, f); Arena.sync(p); }
        if (p.tickCount % 100 == 0) f.recentDamage /= 2;
        if (f.blastJumpTicks > 0) f.blastJumpTicks--;
        f.surge.tick();
        if (f.cloaked) {
            f.cloakMeter = Math.max(0, f.cloakMeter - 0.5f);
            p.setInvisible(true);
            if (f.cloakMeter == 0) { f.cloaked = false; p.setInvisible(false); Arena.sync(p); }
        } else f.cloakMeter = Math.min(100, f.cloakMeter + 0.35f);
        Shooting.tick(p, f);
        double speed = 0.1 * f.cls.speed * (f.scoped ? 0.35 : f.spin > 0 ? 0.5 : 1);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(speed);
        if (p.tickCount % 2 == 0) sendHud(p, f);
    }

    private void sendHud(ServerPlayer p, Fighter f) {
        var held = p.getMainHandItem().getItem() instanceof WeaponItem w ? f.ammo.get(w.type) : null;
        StringBuilder buildings = new StringBuilder();
        if (f.cls == ClassType.BUILDER)
            for (var ent : p.serverLevel().getAllEntities())
                if (ent instanceof ArenaBuilding b && p.getUUID().equals(b.ownerId)) buildings.append(b.status()).append('\n');
        Net.toPlayer(p, new Net.Hud(
                held == null || !held.usesAmmo() ? -1 : held.type.clip > 0 ? held.clip : held.reserve,
                held == null || held.type.clip == 0 ? -1 : held.reserve,
                held != null && held.reloading > 0,
                f.cls == ClassType.MENDER ? (int) f.surge.charge : -1,
                f.cls == ClassType.BUILDER ? f.metal : -1,
                f.cls == ClassType.SHADE ? (int) f.cloakMeter : -1,
                f.scoped, Math.min(100, f.charge * 100 / 66), buildings.toString()));
    }

    @SubscribeEvent public void attack(LivingAttackEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide) return;
        Fighter v = Arena.get(victim);
        if (v != null && v.surge.active > 0) { e.setCanceled(true); return; }
        // a Surge also protects the current beam target
        if (victim.level() instanceof net.minecraft.server.level.ServerLevel level)
            for (ServerPlayer m : level.players()) {
                Fighter mf = Arena.get(m);
                if (mf != null && mf.surge.active > 0 && victim.getUUID().equals(mf.beamTarget)) { e.setCanceled(true); return; }
            }
        var source = e.getSource().getEntity();
        if (source != null && source != victim) {
            Team a = Arena.teamOf(source), b = Arena.teamOf(victim);
            if (a != Team.NONE && a == b) e.setCanceled(true);
        }
    }

    @SubscribeEvent public void knockback(LivingKnockBackEvent e) {
        if (Arena.suppressKnockback) e.setCanceled(true);
    }

    @SubscribeEvent public void fall(LivingFallEvent e) {
        Fighter f = Arena.get(e.getEntity());
        if (f == null) return;
        if (f.blastJumpTicks > 0 || f.cls == ClassType.RUNNER) e.setDistance(Math.max(0, e.getDistance() - 8));
        f.blastJumpTicks = 0;
    }

    @SubscribeEvent public void heal(LivingHealEvent e) {
        if (Arena.enrolled(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent public void death(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level().isClientSide) return;
        var src = e.getSource().getEntity();
        if (!(dead instanceof ServerPlayer || dead instanceof ArenaBuilding) && !(src instanceof ServerPlayer)) return;
        if (!Arena.enrolled(dead) && !Arena.enrolled(src) && !(dead instanceof ArenaBuilding)) return;
        String killer = src == null || src == dead ? "" : src.getName().getString();
        String victim = dead instanceof ArenaBuilding b ? b.kind().title : dead.getName().getString();
        Net.CHANNEL.send(net.minecraftforge.network.PacketDistributor.ALL.noArg(), new Net.Kill(killer,
                Arena.teamOf(src).ordinal(), Arena.killWeapon, victim, Arena.teamOf(dead).ordinal()));
    }

    @SubscribeEvent public void drops(LivingDropsEvent e) {
        if (Arena.enrolled(e.getEntity()) || e.getEntity() instanceof ArenaBuilding) e.setCanceled(true);
    }
    @SubscribeEvent public void pickup(EntityItemPickupEvent e) { if (Arena.enrolled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public void toss(ItemTossEvent e) { if (Arena.enrolled(e.getPlayer())) e.setCanceled(true); }

    @SubscribeEvent public void clone(PlayerEvent.Clone e) {
        var from = e.getOriginal().getPersistentData();
        var to = e.getEntity().getPersistentData();
        for (String k : new String[]{"nf_team", "nf_class", "nf_saved"})
            if (from.contains(k)) to.put(k, from.get(k).copy());
    }

    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Arena.get(p) != null && p.getPersistentData().contains("nf_class"))
            Arena.equip(p, Arena.get(p), ClassType.byId(p.getPersistentData().getInt("nf_class")));
    }
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) Arena.login(p); }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) { if (e.getEntity() instanceof ServerPlayer p) Arena.logout(p); }

    /** Construction and demolition requests from the two tablets. */
    static void build(ServerPlayer p, Fighter f, BuildingKind kind, boolean destroy) {
        if (f.cls != ClassType.BUILDER) return;
        var mine = new java.util.ArrayList<ArenaBuilding>();
        for (var ent : p.serverLevel().getAllEntities())
            if (ent instanceof ArenaBuilding b && p.getUUID().equals(b.ownerId) && b.kind() == kind) mine.add(b);
        if (destroy) { mine.forEach(b -> b.discard()); return; }
        if (!mine.isEmpty() || f.metal < kind.cost) return;
        Vec3 look = p.getLookAngle();
        Vec3 at = p.position().add(new Vec3(look.x, 0, look.z).normalize().scale(1.8));
        var b = NineFold.BUILDING.get().create(p.level());
        b.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
        if (!p.onGround() || !p.level().noCollision(b)
                || p.level().noCollision(b, b.getBoundingBox().move(0, -0.2, 0))) return;
        b.setup(p, kind);
        p.level().addFreshEntity(b);
        f.metal -= kind.cost;
        Arena.sound(b, "build", 1f);
    }
}
