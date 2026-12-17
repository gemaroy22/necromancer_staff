package com.example.elementalblades.client;

import com.example.elementalblades.ElementalBlades;
import com.example.elementalblades.item.ModItems;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Регистрация клиентских штук на шине мода. */
@Mod.EventBusSubscriber(modid = ElementalBlades.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    /** Цвет эффекта хранится в NBT предмета-носителя (fxColor) и красит светящийся слой текстуры (tintindex 0). */
    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> {
            if (tintIndex != 0 || stack.getTag() == null) {
                return 0xFFFFFF;
            }
            return stack.getTag().getInt("fxColor") & 0xFFFFFF;
        }, ModItems.FX.get());
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : ModKeys.CAST) {
            event.register(key);
        }
    }
}
