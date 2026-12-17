package com.example.elementalblades.network;

import com.example.elementalblades.ElementalBlades;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "3";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ElementalBlades.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, ScreenFxPacket.class,
                ScreenFxPacket::encode, ScreenFxPacket::decode, ScreenFxPacket::handle);
        CHANNEL.registerMessage(1, SkillKeyPacket.class,
                SkillKeyPacket::encode, SkillKeyPacket::decode, SkillKeyPacket::handle);
    }
}
