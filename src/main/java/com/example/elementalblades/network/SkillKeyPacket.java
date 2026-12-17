package com.example.elementalblades.network;

import com.example.elementalblades.item.ElementalSwordItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Клиент -> сервер: нажата клавиша скилла, нужно применить скилл index. */
public final class SkillKeyPacket {
    public final int index;

    public SkillKeyPacket(int index) {
        this.index = index;
    }

    public static void encode(SkillKeyPacket m, FriendlyByteBuf buf) {
        buf.writeByte(m.index);
    }

    public static SkillKeyPacket decode(FriendlyByteBuf buf) {
        return new SkillKeyPacket(buf.readByte());
    }

    public static void handle(SkillKeyPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender == null || !(sender.level() instanceof ServerLevel level)) {
                return;
            }
            ItemStack stack = sender.getMainHandItem();
            if (stack.getItem() instanceof ElementalSwordItem sword) {
                sword.handleKey(level, sender, stack, m.index);
            }
        });
        context.setPacketHandled(true);
    }
}
