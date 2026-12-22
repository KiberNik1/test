package dev.ninefold;

import dev.ninefold.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Runs each enrolled player's weapon once per server tick. */
public final class Shooting {
    private Shooting() {}

    record Ray(LivingEntity entity, Vec3 point) {}

    static Ray trace(ServerPlayer p, Vec3 dir, double range) {
        Vec3 from = p.getEyePosition(), to = from.add(dir.scale(range));
        var block = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != HitResult.Type.MISS) to = block.getLocation();
        LivingEntity best = null;
        Vec3 point = to;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(to.subtract(from)).inflate(2))) {
            if (e == p || !e.isAlive()) continue;
            var hit = e.getBoundingBox().inflate(0.1).clip(from, to);
            if (hit.isPresent() && from.distanceToSqr(hit.get()) < from.distanceToSqr(point)) { best = e; point = hit.get(); }
        }
        return new Ray(best, point);
    }

    public static void tick(ServerPlayer p, Fighter f) {
        WeaponType w = p.getMainHandItem().getItem() instanceof WeaponItem i ? i.type : null;
        boolean pressed = f.usePressed;
        f.usePressed = false;
        if (f.airblastCooldown > 0) f.airblastCooldown--;
        for (AmmoState a : f.ammo.values()) {
            // only the weapon in hand advances its reload; others finish their cooldown
            if (a.type == w) {
                boolean was = a.reloading > 0;
                a.tick();
                if (was && a.reloading == 0) Arena.sound(p, "reload", 1f);
            } else { a.reloading = 0; if (a.cooldown > 0) a.cooldown--; }
        }
        if (w == null || !f.ammo.containsKey(w)) { f.scoped = false; f.spin = f.charge = 0; f.beamTarget = null; return; }
        AmmoState ammo = f.ammo.get(w);
        if (w != WeaponType.LONGBARREL) { f.scoped = false; f.charge = 0; }
        if (w != WeaponType.LIFELINE) f.beamTarget = null;
        if (w != WeaponType.ROTARY) f.spin = 0;
        if (ammo.clip == 0 && w.clip > 0 && ammo.reloading == 0 && ammo.cooldown == 0) ammo.startReload();

        if (pressed && (w == WeaponType.VEIL_WATCH || w == WeaponType.SIXSHOOTER || w == WeaponType.STILETTO)) toggleCloak(p, f);
        if (f.cloaked) {
            if (w == WeaponType.VEIL_WATCH && f.attack && ammo.fire()) toggleCloak(p, f);
            return;
        }
        if (pressed) switch (w) {
            case LONGBARREL -> { f.scoped = !f.scoped; f.charge = 0; }
            case LIFELINE -> { if (f.surge.activate()) Arena.sound(p, "surge", 1f); }
            case TACKER -> detonate(f);
            default -> {}
        }
        if (w == WeaponType.LOBBER && pressed) detonate(f);
        if (w == WeaponType.KILN && f.use) airblast(p, f, ammo);
        if (f.scoped && ammo.cooldown == 0) f.charge++;
        if (w == WeaponType.ROTARY) {
            f.spin = f.attack || f.use ? Math.min(17, f.spin + 1) : 0;
            if (f.spin < 17) return;
        }
        if (w == WeaponType.LIFELINE) { beam(p, f); return; }
        if (!f.attack) return;
        if (!ammo.fire()) {
            if (ammo.usesAmmo() && ammo.clip == 0 && ammo.reserve == 0 && p.tickCount % 10 == 0) Arena.sound(p, "empty", 1f);
            return;
        }
        if (f.disguise != null && w.kind != WeaponType.Kind.SAP && w.kind != WeaponType.Kind.DISGUISE
                && w.kind != WeaponType.Kind.CLOAK) { f.disguise = null; Arena.sync(p); }
        fire(p, f, w);
    }

    private static void fire(ServerPlayer p, Fighter f, WeaponType w) {
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle();
        if (w.kind != WeaponType.Kind.FLAME || p.tickCount % 4 == 0) Arena.sound(p, "fire_" + w.id(), 1f);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        switch (w.kind) {
            case HITSCAN -> {
                for (int i = 0; i < w.pellets; i++) {
                    Vec3 dir = look.add(p.getRandom().nextGaussian() * w.spread, p.getRandom().nextGaussian() * w.spread,
                            p.getRandom().nextGaussian() * w.spread).normalize();
                    Ray r = trace(p, dir, w.range);
                    level.sendParticles(ParticleTypes.SMOKE, r.point().x, r.point().y, r.point().z, 1, 0, 0, 0, 0);
                    if (r.entity() != null)
                        Arena.hurt(p, r.entity(), Combat.falloff(w.damage, p.distanceTo(r.entity()), w.range), false, true, w);
                }
            }
            case SNIPE -> {
                Ray r = trace(p, look, w.range);
                if (r.entity() != null) {
                    boolean head = f.scoped && !(r.entity() instanceof ArenaBuilding)
                            && Combat.isHeadshot(r.point().y, r.entity().getY(), r.entity().getBbHeight());
                    Arena.hurt(p, r.entity(), Combat.sniperDamage(f.charge, f.scoped, head), head, false, w);
                }
                f.charge = 0;
            }
            case MELEE, KNIFE -> {
                Ray r = trace(p, look, w.range);
                if (r.entity() instanceof ArenaBuilding b && w == WeaponType.SPANNER && !f.team.enemyOf(b.team())) {
                    b.work(f);
                    Arena.sound(b, "build", 1.3f);
                } else if (r.entity() != null) {
                    LivingEntity v = r.entity();
                    boolean stab = w.kind == WeaponType.Kind.KNIFE && !(v instanceof ArenaBuilding)
                            && Combat.isBackstab(v.getViewVector(1).x, v.getViewVector(1).z, v.getX() - p.getX(), v.getZ() - p.getZ());
                    Arena.hurt(p, v, stab ? Combat.BACKSTAB_DAMAGE : w.damage, stab, !stab, w);
                }
            }
            case ROCKET -> ArenaShot.spawn(p, w, look.scale(1.4));
            case DART -> ArenaShot.spawn(p, w, look.scale(1.8));
            case GRENADE -> ArenaShot.spawn(p, w, look.scale(1.1).add(0, 0.1, 0));
            case STICKY -> {
                f.stickies.removeIf(s -> s.isRemoved());
                if (f.stickies.size() >= 8) f.stickies.remove(0).discard();
                f.stickies.add(ArenaShot.spawn(p, w, look.scale(1.0).add(0, 0.1, 0)));
            }
            case FLAME -> {
                for (int i = 1; i <= 6; i++) {
                    Vec3 at = p.getEyePosition().add(0, -0.3, 0).add(look.scale(i));
                    level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 3, 0.07 * i, 0.07 * i, 0.07 * i, 0.01);
                }
                for (LivingEntity e : cone(p, w.range, 0.9)) {
                    if (Arena.hurt(p, e, w.damage, false, false, w) && !(e instanceof ArenaBuilding)) e.setSecondsOnFire(5);
                }
            }
            case BUILD -> Net.toPlayer(p, new Net.Menu(0));
            case DEMOLISH -> Net.toPlayer(p, new Net.Menu(1));
            case DISGUISE -> Net.toPlayer(p, new Net.Menu(2));
            case SAP -> {
                if (trace(p, look, w.range).entity() instanceof ArenaBuilding b && f.team.enemyOf(b.team())) b.sap(p);
            }
            case CLOAK -> toggleCloak(p, f);
            default -> {}
        }
    }

    private static java.util.List<LivingEntity> cone(ServerPlayer p, double range, double minDot) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> {
            if (e == p || !e.isAlive() || !p.hasLineOfSight(e)) return false;
            Vec3 to = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
            return to.length() <= range && to.normalize().dot(p.getLookAngle()) >= minDot;
        });
    }

    private static void airblast(ServerPlayer p, Fighter f, AmmoState ammo) {
        if (f.airblastCooldown > 0 || ammo.reserve < 20) return;
        ammo.reserve -= 20;
        f.airblastCooldown = 15;
        Arena.sound(p, "airblast", 1f);
        Vec3 look = p.getLookAngle(), at = p.getEyePosition().add(look.scale(2));
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 30, .7, .7, .7, .05);
        for (LivingEntity e : cone(p, 5, 0.7)) {
            if (e instanceof ArenaBuilding) continue;
            if (f.team.enemyOf(Arena.teamOf(e)) || Arena.teamOf(e) == Team.NONE)
                Arena.impulse(e, look.scale(1.1).add(0, 0.35, 0));
            else e.clearFire();
        }
        for (ArenaShot s : p.level().getEntitiesOfClass(ArenaShot.class, p.getBoundingBox().inflate(5),
                s -> s.position().subtract(p.getEyePosition()).normalize().dot(look) > 0.6))
            s.reflect(p, look);
    }

    private static void detonate(Fighter f) {
        f.stickies.forEach(ArenaShot::detonate);
        f.stickies.removeIf(s -> s.isRemoved());
    }

    private static void toggleCloak(ServerPlayer p, Fighter f) {
        if (f.cls != ClassType.SHADE || (!f.cloaked && f.cloakMeter < 10)) return;
        f.cloaked = !f.cloaked;
        p.setInvisible(f.cloaked);
        Arena.sound(p, "fire_veil_watch", f.cloaked ? 0.8f : 1.2f);
        Arena.sync(p);
    }

    private static void beam(ServerPlayer p, Fighter f) {
        if (!f.attack) { f.beamTarget = null; return; }
        LivingEntity t = null;
        if (f.beamTarget != null && p.serverLevel().getEntity(f.beamTarget) instanceof LivingEntity old
                && old.isAlive() && old.distanceTo(p) <= 9 && p.hasLineOfSight(old)) t = old;
        if (t == null) {
            LivingEntity seen = trace(p, p.getLookAngle(), WeaponType.LIFELINE.range).entity();
            Fighter other = Arena.get(seen);
            if (other != null && other.cls != null && !f.team.enemyOf(other.team)) t = seen;
        }
        f.beamTarget = t == null ? null : t.getUUID();
        if (t == null) return;
        boolean hurt = t.getHealth() < t.getMaxHealth();
        if (p.tickCount % 2 == 0) t.setHealth(Math.min(t.getMaxHealth() * 1.0f, t.getHealth() + 2.4f));
        f.surge.heal(hurt);
        if (p.tickCount % 3 == 0) {
            Vec3 a = p.getEyePosition().add(0, -0.4, 0), b = t.getBoundingBox().getCenter();
            for (int i = 1; i < 10; i++) {
                Vec3 q = a.lerp(b, i / 10.0);
                p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            Arena.sound(p, "fire_lifeline", 1f);
        }
    }
}
