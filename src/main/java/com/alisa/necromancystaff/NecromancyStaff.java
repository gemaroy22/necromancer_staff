package com.alisa.necromancystaff;

import com.alisa.necromancystaff.registry.ModItems;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(NecromancyStaff.MODID)
public class NecromancyStaff {
    public static final String MODID = "necromancystaff";

    public NecromancyStaff() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(modEventBus);
        ModItems.TABS.register(modEventBus);
    }
}
