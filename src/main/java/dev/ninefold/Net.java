package dev.ninefold;

import dev.ninefold.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class Net {
    private Net() {}
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(NineFold.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    // client to server
    public record Input(boolean attack, boolean use, boolean reload) {}
    public record Cmd(int op, int arg) {}
    public static final int TEAM = 0, CLASS = 1, BUILD = 2, DEMOLISH = 3, DISGUISE = 4, AIR_JUMP = 5;
    // server to client
    public record State(UUID player, int cls, int team, int disguise, boolean cloaked) {}
    public record Hud(int clip, int reserve, boolean reloading, int surge, int metal, int cloak,
                      boolean scoped, int charge, String buildings) {}
    public record Kill(String killer, int killerTeam, String weapon, String victim, int victimTeam) {}
    public record Impulse(double x, double y, double z) {}
    public record Menu(int which) {}

    private static int id;

    private static <T> void add(Class<T> type, BiConsumer<T, FriendlyByteBuf> enc, Function<FriendlyByteBuf, T> dec,
                                BiConsumer<T, NetworkEvent.Context> handler) {
        CHANNEL.registerMessage(id++, type, enc, dec, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> handler.accept(msg, ctx.get()));
            ctx.get().setPacketHandled(true);
        });
    }

    static void register() {
        add(Input.class, (m, b) -> { b.writeBoolean(m.attack); b.writeBoolean(m.use); b.writeBoolean(m.reload); },
                b -> new Input(b.readBoolean(), b.readBoolean(), b.readBoolean()), (m, c) -> {
                    ServerPlayer p = c.getSender();
                    Fighter f = Arena.get(p);
                    if (f == null || f.cls == null) return;
                    if (m.use && !f.use) f.usePressed = true;
                    f.attack = m.attack;
                    f.use = m.use;
                    if (m.reload && p.getMainHandItem().getItem() instanceof WeaponItem w && f.ammo.containsKey(w.type))
                        f.ammo.get(w.type).startReload();
                });
        add(Cmd.class, (m, b) -> { b.writeByte(m.op); b.writeByte(m.arg); },
                b -> new Cmd(b.readByte(), b.readByte()), (m, c) -> command(c.getSender(), m));
        add(State.class, (m, b) -> { b.writeUUID(m.player); b.writeByte(m.cls); b.writeByte(m.team); b.writeByte(m.disguise); b.writeBoolean(m.cloaked); },
                b -> new State(b.readUUID(), b.readByte(), b.readByte(), b.readByte(), b.readBoolean()),
                (m, c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> dev.ninefold.client.ClientData.state(m)));
        add(Hud.class, (m, b) -> {
                    b.writeInt(m.clip); b.writeInt(m.reserve); b.writeBoolean(m.reloading); b.writeInt(m.surge);
                    b.writeInt(m.metal); b.writeInt(m.cloak); b.writeBoolean(m.scoped); b.writeInt(m.charge); b.writeUtf(m.buildings);
                }, b -> new Hud(b.readInt(), b.readInt(), b.readBoolean(), b.readInt(), b.readInt(), b.readInt(),
                        b.readBoolean(), b.readInt(), b.readUtf()),
                (m, c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> dev.ninefold.client.ClientData.hud = m));
        add(Kill.class, (m, b) -> { b.writeUtf(m.killer); b.writeByte(m.killerTeam); b.writeUtf(m.weapon); b.writeUtf(m.victim); b.writeByte(m.victimTeam); },
                b -> new Kill(b.readUtf(), b.readByte(), b.readUtf(), b.readUtf(), b.readByte()),
                (m, c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> dev.ninefold.client.ClientData.kill(m)));
        add(Impulse.class, (m, b) -> { b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z); },
                b -> new Impulse(b.readDouble(), b.readDouble(), b.readDouble()),
                (m, c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> dev.ninefold.client.ClientEvents.impulse(m)));
        add(Menu.class, (m, b) -> b.writeByte(m.which), b -> new Menu(b.readByte()),
                (m, c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> dev.ninefold.client.Menus.open(m.which)));
    }

    private static void command(ServerPlayer p, Cmd m) {
        if (m.op == TEAM) { Arena.chooseTeam(p, Team.byId(m.arg)); return; }
        if (m.op == CLASS) { Arena.chooseClass(p, ClassType.byId(m.arg)); return; }
        Fighter f = Arena.get(p);
        if (f == null || f.cls == null || !p.isAlive()) return;
        if (m.op == BUILD || m.op == DEMOLISH) ServerEvents.build(p, f, BuildingKind.byId(m.arg), m.op == DEMOLISH);
        if (m.op == DISGUISE && f.cls == ClassType.SHADE) { f.disguise = ClassType.byId(m.arg); Arena.sync(p); }
        if (m.op == AIR_JUMP && f.cls == ClassType.RUNNER) { p.fallDistance = 0; Arena.sound(p, "jump", 1f); }
    }

    public static void toPlayer(ServerPlayer p, Object msg) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg); }
    public static void toServer(Object msg) { CHANNEL.sendToServer(msg); }
}
