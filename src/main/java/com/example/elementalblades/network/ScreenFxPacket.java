package com.example.elementalblades.network;

import com.example.elementalblades.client.ClientScreenFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Эффект экрана: тряска камеры и цветная вспышка. Сила затухает с расстоянием до точки (x, y, z).
 * flashColor — ARGB: альфа задаёт максимальную яркость вспышки.
 */
public final class ScreenFxPacket {
    public final double x;
    public final double y;
    public final double z;
    public final float radius;
    public final float shake;
    public final int shakeTicks;
    public final int flashColor;
    public final int flashTicks;

    public ScreenFxPacket(double x, double y, double z, float radius,
                          float shake, int shakeTicks, int flashColor, int flashTicks) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.radius = radius;
        this.shake = shake;
        this.shakeTicks = shakeTicks;
        this.flashColor = flashColor;
        this.flashTicks = flashTicks;
    }

    public static void encode(ScreenFxPacket m, FriendlyByteBuf buf) {
        buf.writeDouble(m.x);
        buf.writeDouble(m.y);
        buf.writeDouble(m.z);
        buf.writeFloat(m.radius);
        buf.writeFloat(m.shake);
        buf.writeVarInt(m.shakeTicks);
        buf.writeInt(m.flashColor);
        buf.writeVarInt(m.flashTicks);
    }

    public static ScreenFxPacket decode(FriendlyByteBuf buf) {
        return new ScreenFxPacket(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(),
                buf.readFloat(), buf.readVarInt(), buf.readInt(), buf.readVarInt());
    }

    public static void handle(ScreenFxPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientScreenFx.receive(m)));
        context.setPacketHandled(true);
    }
}
