package dev.ninefold;

import dev.ninefold.core.Team;
import dev.ninefold.core.WeaponType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Rockets, grenades, tack charges and syringe darts. */
public class ArenaShot extends Entity {
    private static final EntityDataAccessor<Integer> WEAPON =
            SynchedEntityData.defineId(ArenaShot.class, EntityDataSerializers.INT);
    public ServerPlayer owner;
    private boolean stuck;

    public ArenaShot(EntityType<? extends ArenaShot> type, Level level) { super(type, level); }

    public static ArenaShot spawn(ServerPlayer owner, WeaponType w, Vec3 velocity) {
        ArenaShot s = new ArenaShot(NineFold.SHOT.get(), owner.level());
        s.owner = owner;
        s.entityData.set(WEAPON, w.ordinal());
        Vec3 eye = owner.getEyePosition().add(0, -0.15, 0);
        s.setPos(eye.x, eye.y, eye.z);
        s.setDeltaMovement(velocity);
        owner.level().addFreshEntity(s);
        return s;
    }

    public WeaponType weapon() { return WeaponType.values()[entityData.get(WEAPON)]; }
    public boolean armed() { return tickCount > 14; }

    @Override protected void defineSynchedData() { entityData.define(WEAPON, WeaponType.SKYTUBE.ordinal()); }

    @Override public void tick() {
        super.tick();
        WeaponType w = weapon();
        if (!level().isClientSide && (owner == null || owner.isRemoved() || !Arena.enrolled(owner)
                || (w.kind != WeaponType.Kind.STICKY && tickCount > 100) || tickCount > 2400)) { discard(); return; }
        if (stuck) return;
        boolean gravity = w.kind == WeaponType.Kind.GRENADE || w.kind == WeaponType.Kind.STICKY;
        Vec3 v = getDeltaMovement();
        if (gravity) v = v.add(0, -0.05, 0);
        Vec3 from = position(), to = from.add(v);
        BlockHitResult block = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();

        if (!level().isClientSide && w.kind != WeaponType.Kind.STICKY) {
            LivingEntity hit = firstHit(from, end);
            if (hit != null) { impact(hit, hit.getBoundingBox().getCenter().lerp(position(), 0.6)); return; }
        }
        if (block.getType() != HitResult.Type.MISS) {
            if (w.kind == WeaponType.Kind.GRENADE) { // bounce off the struck face
                var axis = block.getDirection().getAxis();
                v = new Vec3(axis == net.minecraft.core.Direction.Axis.X ? -v.x : v.x,
                        axis == net.minecraft.core.Direction.Axis.Y ? -v.y : v.y,
                        axis == net.minecraft.core.Direction.Axis.Z ? -v.z : v.z).scale(0.55);
                setDeltaMovement(v);
            } else if (w.kind == WeaponType.Kind.STICKY) {
                Vec3 p = end.subtract(v.normalize().scale(0.1));
                setPos(p.x, p.y, p.z);
                setDeltaMovement(Vec3.ZERO);
                stuck = true;
            } else if (!level().isClientSide) {
                impact(null, end.subtract(v.normalize().scale(0.1)));
            }
        } else {
            setDeltaMovement(v);
            setPos(to.x, to.y, to.z);
        }
        if (!level().isClientSide && w.kind == WeaponType.Kind.GRENADE && tickCount >= 46) impact(null, position());
    }

    private LivingEntity firstHit(Vec3 from, Vec3 to) {
        EntityHitResult r = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level(), this, from, to,
                getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                e -> e instanceof LivingEntity l && l.isAlive() && e != owner
                        && (Arena.teamOf(e) == Team.NONE || Arena.teamOf(owner).enemyOf(Arena.teamOf(e))));
        return r == null ? null : (LivingEntity) r.getEntity();
    }

    private void impact(LivingEntity hit, Vec3 at) {
        WeaponType w = weapon();
        if (w.kind == WeaponType.Kind.DART) {
            if (hit != null) Arena.hurt(owner, hit, w.damage, false, true, w);
        } else {
            Arena.explode((ServerLevel) level(), at, owner, w.damage, w);
        }
        discard();
    }

    public void detonate() {
        if (!isRemoved() && armed()) {
            Arena.explode((ServerLevel) level(), position(), owner, weapon().damage, weapon());
            discard();
        }
    }

    /** Air blast: the projectile now flies for the reflecting player. */
    public void reflect(ServerPlayer by, Vec3 direction) {
        if (owner == null || !Arena.teamOf(by).enemyOf(Arena.teamOf(owner))) return;
        owner = by;
        stuck = false;
        tickCount = 0;
        setDeltaMovement(direction.scale(Math.max(0.9, getDeltaMovement().length() * 1.1)));
        hurtMarked = true;
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
