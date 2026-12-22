package dev.ninefold;

import dev.ninefold.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import java.util.UUID;

public class ArenaBuilding extends Mob {
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ArenaBuilding.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TEAM = SynchedEntityData.defineId(ArenaBuilding.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LEVEL = SynchedEntityData.defineId(ArenaBuilding.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SAPPED = SynchedEntityData.defineId(ArenaBuilding.class, EntityDataSerializers.BOOLEAN);
    public UUID ownerId;
    private int upgradeMetal, warpCooldown;
    private ServerPlayer sapper;

    public ArenaBuilding(EntityType<? extends ArenaBuilding> type, Level level) {
        super(type, level);
        setNoAi(true);
        setPersistenceRequired();
    }

    public void setup(ServerPlayer owner, BuildingKind kind) {
        ownerId = owner.getUUID();
        entityData.set(KIND, kind.ordinal());
        entityData.set(TEAM, Arena.teamOf(owner).ordinal());
        setLevel(1);
        setHealth(getMaxHealth());
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(KIND, 0);
        entityData.define(TEAM, 0);
        entityData.define(LEVEL, 1);
        entityData.define(SAPPED, false);
    }

    public BuildingKind kind() { return BuildingKind.byId(entityData.get(KIND)); }
    public Team team() { return Team.byId(entityData.get(TEAM)); }
    public int tier() { return entityData.get(LEVEL); }
    public boolean sapped() { return entityData.get(SAPPED); }

    private void setLevel(int l) {
        entityData.set(LEVEL, l);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(BuildingKind.maxHealth(l));
    }

    public void sap(ServerPlayer by) { sapper = by; entityData.set(SAPPED, true); }

    /** Spanner hit: remove a jammer first, then repair, then upgrade. */
    public void work(Fighter f) {
        if (sapped()) { entityData.set(SAPPED, false); sapper = null; return; }
        if (getHealth() < getMaxHealth() && f.metal > 0) {
            float heal = Math.min(Math.min(35, getMaxHealth() - getHealth()), f.metal * 3);
            setHealth(getHealth() + heal);
            f.metal -= (int) Math.ceil(heal / 3);
        } else if (tier() < 3 && f.metal > 0) {
            int put = Math.min(25, f.metal);
            f.metal -= put;
            upgradeMetal += put;
            if (upgradeMetal >= BuildingKind.UPGRADE_COST) {
                upgradeMetal = 0;
                setLevel(tier() + 1);
                setHealth(getMaxHealth());
            }
        }
    }

    public String status() {
        return kind().title + " L" + tier() + "  " + (int) getHealth() + "/" + (int) getMaxHealth() + (sapped() ? "  JAMMED" : "");
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (warpCooldown > 0) warpCooldown--;
        if (sapped()) {
            if (tickCount % 10 == 0) {
                if (sapper != null && sapper.isAlive()) Arena.hurt(sapper, this, 12, false, false, WeaponType.JAMMER);
                else { entityData.set(SAPPED, false); sapper = null; }
            }
            return;
        }
        switch (kind()) {
            case TURRET -> turret(level);
            case SUPPLY -> supply(level);
            case WARP_IN -> warp(level);
            default -> {}
        }
    }

    private boolean valid(LivingEntity e) {
        if (e == this || !e.isAlive() || !hasLineOfSight(e)) return false;
        if (e instanceof Enemy) return true;
        if (!team().enemyOf(Arena.teamOf(e))) return false;
        Fighter f = Arena.get(e);
        return f == null || (!f.cloaked && f.disguise == null);
    }

    private void turret(ServerLevel level) {
        if (tickCount % BuildingKind.turretInterval(tier()) != 0) return;
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(18), this::valid)
                .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (target == null) return;
        float yaw = (float) Math.toDegrees(Math.atan2(-(target.getX() - getX()), target.getZ() - getZ()));
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner == null) return;
        var from = position().add(0, 0.9, 0);
        var step = target.getBoundingBox().getCenter().subtract(from).scale(1 / 8.0);
        for (int i = 1; i < 8; i++) {
            var p = from.add(step.scale(i));
            level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        Arena.sound(this, "fire_buzz_smg", 0.8f);
        Arena.hurt(owner, target, BuildingKind.turretDamage(tier()), false, false, null);
    }

    private void supply(ServerLevel level) {
        if (tickCount % 20 != 0) return;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(3))) {
            Fighter f = Arena.get(p);
            if (f == null || f.cls == null || (team().enemyOf(f.team) && f.disguise == null)) continue;
            p.heal(0); // natural healing is disabled for fighters; set health directly
            p.setHealth(Math.min(p.getMaxHealth(), p.getHealth() + 8 + 4 * tier()));
            f.ammo.values().forEach(a -> a.resupply(0.1f * tier()));
            f.metal = Math.min(BuildingKind.MAX_METAL, f.metal + 20);
        }
    }

    private void warp(ServerLevel level) {
        if (warpCooldown > 0) return;
        var exit = level.getEntitiesOfClass(ArenaBuilding.class, getBoundingBox().inflate(128),
                b -> b.kind() == BuildingKind.WARP_OUT && b.isAlive() && ownerId.equals(b.ownerId)).stream().findFirst().orElse(null);
        if (exit == null || exit.sapped()) return;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(0.1))) {
            if (!Arena.enrolled(p) || team().enemyOf(Arena.teamOf(p))) continue;
            p.teleportTo(exit.getX(), exit.getY() + 0.6, exit.getZ());
            Arena.sound(exit, "build", 1.6f);
            warpCooldown = Math.max(40, 220 - 60 * tier());
            break;
        }
    }

    @Override public boolean isPushable() { return false; }
    @Override public void push(Entity e) {}
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public void knockback(double a, double b, double c) {}

    @Override public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("Kind", entityData.get(KIND));
        t.putInt("Team", entityData.get(TEAM));
        t.putInt("Tier", tier());
        if (ownerId != null) t.putUUID("Owner", ownerId);
    }

    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(KIND, t.getInt("Kind"));
        entityData.set(TEAM, t.getInt("Team"));
        setLevel(Math.max(1, t.getInt("Tier")));
        if (t.hasUUID("Owner")) ownerId = t.getUUID("Owner");
    }
}
