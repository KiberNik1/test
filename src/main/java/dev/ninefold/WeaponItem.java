package dev.ninefold;

import dev.ninefold.core.WeaponType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class WeaponItem extends Item {
    public final WeaponType type;
    public WeaponItem(WeaponType type) { super(new Item.Properties().stacksTo(1)); this.type = type; }
    @Override public Component getName(ItemStack stack) { return Component.literal(type.title); }
}
