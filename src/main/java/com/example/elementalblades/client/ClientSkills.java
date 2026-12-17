package com.example.elementalblades.client;

import com.example.elementalblades.ElementalBlades;
import com.example.elementalblades.item.ElementalSwordItem;
import com.example.elementalblades.network.ModNetwork;
import com.example.elementalblades.network.SkillKeyPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Меню скиллов слева снизу и обработка клавиш Z / X / C.
 * Кулдауны читаются прямо из NBT меча в руке (их синхронизирует сервер).
 */
@Mod.EventBusSubscriber(modid = ElementalBlades.MODID, value = Dist.CLIENT)
public final class ClientSkills {
    // --- положение и размеры меню (в GUI-пикселях); можно подвигать под себя ---
    private static final int MARGIN_LEFT = 6;
    private static final int MARGIN_BOTTOM = 6;
    private static final int WIDTH = 150;
    private static final int HEADER_HEIGHT = 14;
    private static final int ROW_HEIGHT = 22;

    private ClientSkills() {
    }

    // ------------------------------------------------------------------ клавиши

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ItemStack stack = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
        ElementalSwordItem sword = stack.getItem() instanceof ElementalSwordItem s ? s : null;
        boolean active = sword != null && mc.screen == null;

        // consumeClick вызываем всегда, чтобы нажатия не копились, пока меч не в руке
        for (int i = 0; i < ModKeys.CAST.length; i++) {
            while (ModKeys.CAST[i].consumeClick()) {
                if (active && i < sword.skillCount()) {
                    ModNetwork.CHANNEL.sendToServer(new SkillKeyPacket(i));
                }
            }
        }
    }

    // ------------------------------------------------------------------ меню

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof ElementalSwordItem sword)) {
            return;
        }

        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;
        int rows = sword.skillCount();
        int theme = 0xFF000000 | sword.getThemeColor();
        int dim = 0xFF000000 | darken(sword.getThemeColor(), 0.35F);
        long now = mc.level.getGameTime();

        int x = MARGIN_LEFT;
        int top = event.getWindow().getGuiScaledHeight() - MARGIN_BOTTOM - HEADER_HEIGHT - rows * ROW_HEIGHT;

        // шапка: название оружия
        g.fill(x, top, x + WIDTH, top + HEADER_HEIGHT - 2, 0xB0000000);
        g.fill(x, top, x + 2, top + HEADER_HEIGHT - 2, theme);
        // в меню названия всегда английские (отдельные ключи hud.*), чтобы не зависеть от языка клиента
        g.drawString(font, Component.translatable("hud." + sword.getDescriptionId()), x + 6, top + 3, theme, true);
        String killsText = Component.translatable("hud.elementalblades.kills", ElementalSwordItem.getKills(stack)).getString();
        g.drawString(font, killsText, x + WIDTH - font.width(killsText) - 4, top + 3, 0xFFFFD27A, true);

        for (int i = 0; i < rows; i++) {
            int y = top + HEADER_HEIGHT + i * ROW_HEIGHT;
            int bottom = y + ROW_HEIGHT - 2;
            int left = sword.cooldownLeft(stack, i, now);
            int total = Math.max(1, sword.getSkillCooldown(i));
            int kills = ElementalSwordItem.getKills(stack);
            int need = ElementalSwordItem.unlockKills(i);
            boolean unlocked = kills >= need || (mc.player != null && mc.player.isCreative());
            int lag = ElementalSwordItem.lagLeft(stack, now);
            boolean ready = left <= 0 && unlocked && lag <= 0;

            // фон строки; слева полоска цвета стихии, когда скилл готов
            g.fill(x, y, x + WIDTH, bottom, 0xA0000000);
            g.fill(x, y, x + 2, bottom, ready ? theme : 0xFF404040);

            // клавиша
            int keyBg = ready ? dim : 0xFF303030;
            g.fill(x + 3, y + 3, x + 19, bottom - 3, keyBg);
            Component key = ModKeys.CAST[Math.min(i, ModKeys.CAST.length - 1)].getTranslatedKeyMessage();
            g.drawCenteredString(font, key, x + 11, y + (ROW_HEIGHT - 2 - 8) / 2, ready ? 0xFFFFFFFF : 0xFF888888);

            // название скилла
            Component name = Component.translatable("hud." + sword.skillNameKey(i));
            g.drawString(font, name, x + 24, y + 3, ready ? 0xFFE0E0E0 : 0xFF888888, true);

            // полоса кулдауна и секунды
            int barX = x + 24;
            int barW = WIDTH - 24 - 6;
            int barY = bottom - 6;
            g.fill(barX, barY, barX + barW, barY + 3, 0xFF202020);
            float filled = !unlocked ? Math.min(1.0F, (float) kills / need) : (ready ? 1.0F : (left > 0 ? 1.0F - (float) left / total : 1.0F - (float) lag / ElementalSwordItem.ENDLAG_MAX));
            g.fill(barX, barY, barX + Mth.floor(barW * filled), barY + 3, ready ? theme : (unlocked ? 0xFF707070 : 0xFF8A6A20));
            if (!unlocked) {
                String progress = kills + "/" + need;
                g.drawString(font, progress, x + WIDTH - font.width(progress) - 4, y + 3, 0xFFFFD27A, true);
            } else if (!ready) {
                String seconds = String.format("%.1f", Math.max(left, lag) / 20.0F);
                g.drawString(font, seconds, x + WIDTH - font.width(seconds) - 4, y + 3, 0xFFFFFFFF, true);
            }
        }
    }

    private static int darken(int rgb, float factor) {
        int r = (int) (((rgb >> 16) & 0xFF) * factor);
        int gr = (int) (((rgb >> 8) & 0xFF) * factor);
        int b = (int) ((rgb & 0xFF) * factor);
        return (r << 16) | (gr << 8) | b;
    }
}
