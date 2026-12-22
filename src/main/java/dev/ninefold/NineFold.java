package dev.ninefold;

import dev.ninefold.core.WeaponType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.*;

@Mod(NineFold.ID)
public class NineFold {
    public static final String ID = "ninefold";

    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);

    public static final Map<WeaponType, RegistryObject<Item>> WEAPONS = new EnumMap<>(WeaponType.class);
    public static final Map<String, RegistryObject<Item>> SHOT_ITEMS = new HashMap<>();
    public static final Map<String, RegistryObject<SoundEvent>> SOUND = new HashMap<>();

    static {
        for (WeaponType w : WeaponType.values()) {
            WEAPONS.put(w, ITEMS.register(w.id(), () -> new WeaponItem(w)));
            sound("fire_" + w.id());
        }
        for (String s : new String[]{"rocket", "grenade", "sticky", "dart"})
            SHOT_ITEMS.put(s, ITEMS.register("shot_" + s, () -> new Item(new Item.Properties())));
        for (String s : new String[]{"reload", "explode", "hit", "crit", "jump", "airblast", "build", "surge", "empty"}) sound(s);
    }

    private static void sound(String name) {
        SOUND.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name))));
    }

    public static final RegistryObject<EntityType<ArenaShot>> SHOT = ENTITIES.register("shot", () ->
            EntityType.Builder.<ArenaShot>of(ArenaShot::new, MobCategory.MISC).sized(0.3f, 0.3f)
                    .clientTrackingRange(8).updateInterval(1).build("shot"));
    public static final RegistryObject<EntityType<ArenaBuilding>> BUILDING = ENTITIES.register("building", () ->
            EntityType.Builder.<ArenaBuilding>of(ArenaBuilding::new, MobCategory.MISC).sized(0.9f, 1.1f)
                    .clientTrackingRange(8).build("building"));

    public NineFold() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(BUILDING.get(), Mob.createMobAttributes().build()));
        Net.register();
        MinecraftForge.EVENT_BUS.register(new ServerEvents());
    }
}
