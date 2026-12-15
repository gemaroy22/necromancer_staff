package com.alisa.necromancystaff.registry;

import com.alisa.necromancystaff.NecromancyStaff;
import com.alisa.necromancystaff.item.NecromancyStaffItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, NecromancyStaff.MODID);

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NecromancyStaff.MODID);

    public static final RegistryObject<Item> NECROMANCY_STAFF = ITEMS.register("necromancy_staff",
            () -> new NecromancyStaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(64)));

    public static final RegistryObject<CreativeModeTab> NECRO_TAB = TABS.register("necro_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.necromancystaff"))
                    .icon(() -> new ItemStack(NECROMANCY_STAFF.get()))
                    .displayItems((params, output) -> output.accept(NECROMANCY_STAFF.get()))
                    .build());
}
