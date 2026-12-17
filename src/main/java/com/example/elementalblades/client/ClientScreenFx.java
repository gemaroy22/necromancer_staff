package com.example.elementalblades.client;

import com.example.elementalblades.ElementalBlades;
import com.example.elementalblades.network.ScreenFxPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Клиентская часть эффектов экрана: тряска камеры и цветная вспышка поверх интерфейса. */
@Mod.EventBusSubscriber(modid = ElementalBlades.MODID, value = Dist.CLIENT)
public final class ClientScreenFx {
    private static float shakeStrength;
    private static int shakeLeft;
    private static int shakeTotal = 1;

    private static int flashColor;
    private static float flashFactor;
    private static int flashLeft;
    private static int flashTotal = 1;

    private ClientScreenFx() {
    }

    /** Вызывается из пакета (только на клиенте). */
    public static void receive(ScreenFxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        double dist = mc.player.position().distanceTo(new Vec3(p.x, p.y, p.z));
        float factor = (float) Math.max(0.0, 1.0 - dist / Math.max(p.radius, 1.0F));
        if (factor <= 0.0F) {
            return;
        }

        float strength = p.shake * factor;
        if (p.shakeTicks > 0 && strength > 0.01F && strength >= currentShake()) {
            shakeStrength = strength;
            shakeLeft = p.shakeTicks;
            shakeTotal = p.shakeTicks;
        }

        float alpha = ((p.flashColor >>> 24) & 0xFF) * factor;
        if (p.flashTicks > 0 && alpha > 1.0F && alpha >= currentFlashAlpha()) {
            flashColor = p.flashColor;
            flashFactor = factor;
            flashLeft = p.flashTicks;
            flashTotal = p.flashTicks;
        }
    }

    private static float currentShake() {
        return shakeLeft > 0 ? shakeStrength * shakeLeft / shakeTotal : 0.0F;
    }

    private static float currentFlashAlpha() {
        return flashLeft > 0 ? ((flashColor >>> 24) & 0xFF) * flashFactor * flashLeft / flashTotal : 0.0F;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (shakeLeft > 0) {
            shakeLeft--;
        }
        if (flashLeft > 0) {
            flashLeft--;
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeLeft <= 0) {
            return;
        }
        double partial = event.getPartialTick();
        float progress = Mth.clamp((float) ((shakeLeft - partial) / shakeTotal), 0.0F, 1.0F);
        float amp = shakeStrength * progress;

        Minecraft mc = Minecraft.getInstance();
        double time = (mc.level != null ? mc.level.getGameTime() : 0L) + partial;

        event.setYaw(event.getYaw() + (float) (Math.sin(time * 2.1) + 0.5 * Math.sin(time * 5.3)) * amp);
        event.setPitch(event.getPitch() + (float) (Math.cos(time * 2.7) + 0.5 * Math.sin(time * 6.1)) * amp);
        event.setRoll(event.getRoll() + (float) Math.sin(time * 3.3) * amp * 1.6F);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (flashLeft <= 0) {
            return;
        }
        float progress = Mth.clamp((float) ((flashLeft - event.getPartialTick()) / flashTotal), 0.0F, 1.0F);
        int baseAlpha = (flashColor >>> 24) & 0xFF;
        int alpha = (int) (baseAlpha * flashFactor * progress * progress);
        if (alpha <= 0) {
            return;
        }
        int color = (Mth.clamp(alpha, 0, 255) << 24) | (flashColor & 0xFFFFFF);
        event.getGuiGraphics().fill(0, 0,
                event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight(), color);
    }
}
