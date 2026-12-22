package dev.ninefold;

import dev.ninefold.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import java.util.*;

public final class Arena {
    private Arena() {}
    private static final Map<UUID, Fighter> FIGHTERS = new HashMap<>();
    static boolean suppressKnockback;
    static String killWeapon = "";

    public static Fighter get(Entity e) { return e instanceof ServerPlayer p ? FIGHTERS.get(p.getUUID()) : null; }
    public static boolean enrolled(Entity e) { Fighter f = get(e); return f != null && f.cls != null; }

    public static Team teamOf(Entity e) {
        if (e instanceof ArenaBuilding b) return b.team();
        Fighter f = get(e);
        return f == null ? Team.NONE : f.team;
    }

    public static void chooseTeam(ServerPlayer p, Team team) {
        if (team == Team.NONE) return;
        Fighter f = FIGHTERS.computeIfAbsent(p.getUUID(), k -> new Fighter());
        if (f.team == team) return;
        f.team = team;
        p.getPersistentData().putInt("nf_team", team.ordinal());
        p.sendSystemMessage(Component.literal("You joined " + team.title + ". Press B to pick a class."));
        if (f.cls != null) p.kill();
        sync(p);
    }

    public static void chooseClass(ServerPlayer p, ClassType cls) {
        if (cls == null || !p.isAlive() || p.isSpectator()) return;
        Fighter f = FIGHTERS.get(p.getUUID());
        if (f == null || f.team == Team.NONE) { p.sendSystemMessage(Component.literal("Pick a team first (U).")); return; }
        CompoundTag data = p.getPersistentData();
        data.putInt("nf_class", cls.ordinal());
        if (f.cls != null) { f.cls = cls; p.kill(); return; } // switching class costs a life
        if (!data.contains("nf_saved")) {
            data.put("nf_saved", p.getInventory().save(new ListTag())); // restored on /ninefold leave
        }
        equip(p, f, cls);
    }

    static void equip(ServerPlayer p, Fighter f, ClassType cls) {
        f.reset(cls);
        p.getInventory().clearContent();
        giveKit(p, f);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(cls.health);
        p.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.1 * cls.speed);
        p.setHealth(cls.health);
        p.getInventory().selected = 0;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
        sync(p);
    }

    static void giveKit(ServerPlayer p, Fighter f) {
        for (int i = 0; i < f.cls.loadout.size(); i++) {
            WeaponType w = f.cls.loadout.get(i);
            if (!p.getInventory().getItem(i).is(NineFold.WEAPONS.get(w).get()))
                p.getInventory().setItem(i, new ItemStack(NineFold.WEAPONS.get(w).get()));
        }
    }

    public static void login(ServerPlayer p) {
        CompoundTag d = p.getPersistentData();
        if (!d.contains("nf_team")) return;
        Fighter f = new Fighter();
        f.team = Team.byId(d.getInt("nf_team"));
        FIGHTERS.put(p.getUUID(), f);
        if (d.contains("nf_class") && d.contains("nf_saved")) equip(p, f, ClassType.byId(d.getInt("nf_class")));
        for (ServerPlayer other : p.server.getPlayerList().getPlayers()) Net.toPlayer(p, stateOf(other));
    }

    public static void logout(ServerPlayer p) {
        Fighter f = FIGHTERS.remove(p.getUUID());
        if (f != null) f.stickies.forEach(Entity::discard);
    }

    public static void leave(ServerPlayer p) {
        Fighter f = FIGHTERS.remove(p.getUUID());
        CompoundTag d = p.getPersistentData();
        if (f != null) f.stickies.forEach(Entity::discard);
        if (d.contains("nf_saved")) {
            p.getInventory().clearContent();
            p.getInventory().load(d.getList("nf_saved", 10));
        }
        d.remove("nf_saved"); d.remove("nf_team"); d.remove("nf_class");
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        p.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.1);
        p.setHealth(20);
        p.setInvisible(false);
        sync(p);
    }

    static Net.State stateOf(ServerPlayer p) {
        Fighter f = get(p);
        if (f == null || f.cls == null) return new Net.State(p.getUUID(), -1, f == null ? 0 : f.team.ordinal(), -1, false);
        return new Net.State(p.getUUID(), f.cls.ordinal(), f.team.ordinal(),
                f.disguise == null ? -1 : f.disguise.ordinal(), f.cloaked);
    }

    static void sync(ServerPlayer p) { Net.CHANNEL.send(PacketDistributor.ALL.noArg(), stateOf(p)); }

    public static void sound(Entity at, String name, float pitch) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), NineFold.SOUND.get(name).get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, pitch);
    }

    /** All weapon damage goes through here so that teams, crits and Surge credit stay consistent. */
    public static boolean hurt(ServerPlayer attacker, LivingEntity victim, float dmg, boolean crit,
                               boolean canRandomCrit, WeaponType weapon) {
        if (attacker != victim && teamOf(attacker).enemyOf(teamOf(victim)) == false && teamOf(victim) != Team.NONE) return false;
        Fighter f = get(attacker);
        if (!crit && canRandomCrit && f != null && attacker != victim
                && attacker.getRandom().nextFloat() < Combat.critChance(f.recentDamage)) {
            crit = true;
            dmg *= 3;
        }
        killWeapon = weapon == null ? "Turret" : weapon.title;
        suppressKnockback = true;
        victim.invulnerableTime = 0;
        boolean done = victim.hurt(attacker.damageSources().playerAttack(attacker), dmg);
        suppressKnockback = false;
        killWeapon = "";
        if (done && attacker != victim) {
            if (f != null) f.recentDamage += (int) Math.min(dmg, 300);
            sound(attacker, crit ? "crit" : "hit", 1f);
            if (crit && attacker.level() instanceof ServerLevel level)
                level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getEyeY(), victim.getZ(), 20, .3, .3, .3, .2);
        }
        return done;
    }

    /** Explosion without block damage; also produces blast jumps. */
    public static void explode(ServerLevel level, Vec3 at, ServerPlayer owner, float damage, WeaponType weapon) {
        double radius = 3.6;
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, .3, .3, .3, 0);
        level.playSound(null, at.x, at.y, at.z, NineFold.SOUND.get("explode").get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 1f);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(at, at).inflate(radius + 2))) {
            Vec3 centre = e.position().add(0, e.getBbHeight() * 0.5, 0);
            // distance to the hitbox, so direct and ground hits count as close
            double dist = Math.sqrt(e.getBoundingBox().distanceToSqr(at));
            if (dist >= radius) continue;
            boolean self = e == owner;
            if (!self && teamOf(e) != Team.NONE && !teamOf(owner).enemyOf(teamOf(e))) continue;
            float dmg = Combat.splash(damage, dist, radius) * (self ? 0.4f : 1f);
            hurt(owner, e, dmg, false, !self, weapon);
            if (e instanceof ArenaBuilding) continue;
            Vec3 d = centre.subtract(at);
            double[] j = Movement.blastImpulse(d.x, d.y, d.z, radius + 1, self ? 1.25 : 0.6);
            impulse(e, new Vec3(j[0], j[1], j[2]));
            if (self) { Fighter f = get(owner); if (f != null) f.blastJumpTicks = 100; }
        }
    }

    public static void impulse(LivingEntity e, Vec3 v) {
        if (e instanceof ServerPlayer p) Net.toPlayer(p, new Net.Impulse(v.x, v.y, v.z));
        else { e.setDeltaMovement(e.getDeltaMovement().add(v)); e.hurtMarked = true; }
    }
}
